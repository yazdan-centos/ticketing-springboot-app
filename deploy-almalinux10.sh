#!/usr/bin/env bash
# Dedicated fresh AlmaLinux 10 host. Run as root. See docs/deployment.md.
set -Eeuo pipefail
umask 022
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
export LC_ALL=C.UTF-8
ip=141.11.32.30
api_repo=${API_REPO:-https://github.com/yazdan-centos/ticketing-springboot-app.git}
web_repo=${WEB_REPO:-https://github.com/yazdan-centos/ticketing-app.git}
etc=/etc/ticketing
app=/opt/ticketing
web=/var/www/ticketing
cache=/var/cache/ticketing
envfile=$etc/backend.env
unit=/etc/systemd/system/ticketing-backend.service
site=/etc/nginx/conf.d/ticketing.conf

die() { echo "ERROR: $*" >&2; exit 1; }
log() { printf '\n==> %s\n' "$*"; }
trap 'echo "Deployment failed at line $LINENO. Inspect journalctl -u ticketing-backend -u nginx -u postgresql." >&2' ERR

# Replace files atomically, retaining the existing inode on unchanged runs.
publish() {
    local src=$1 dest=$2 mode=$3
    if ! cmp -s "$src" "$dest"; then
        install -m "$mode" "$src" "$dest.new"
        mv -Tf "$dest.new" "$dest"
    fi
    chmod "$mode" "$dest"
    restorecon "$dest"
}

packages() {
    log "Installing prerequisites"
    local deps=(ca-certificates git openssh-clients tar gzip unzip openssl diffutils
        util-linux iproute shadow-utils nginx postgresql-server postgresql nodejs nodejs-npm
        firewalld policycoreutils policycoreutils-python-utils httpd-tools fontconfig)
    command -v curl >/dev/null || deps+=(curl)
    dnf -y install "${deps[@]}"
    if [[ -z ${JAVA17_HOME:-} ]]; then
        if ! rpm -q java-17-amazon-corretto-devel >/dev/null; then
            dnf -y --repofrompath="corretto17,https://yum.corretto.aws/$(uname -m)" \
                --setopt=corretto17.gpgcheck=1 \
                --setopt=corretto17.gpgkey=https://yum.corretto.aws/corretto.key \
                install java-17-amazon-corretto-devel
        fi
        JAVA17_HOME=$(rpm -ql java-17-amazon-corretto-devel | sed -n 's|/bin/javac$||p' | head -1)
    fi
    [[ $JAVA17_HOME =~ ^/[a-zA-Z0-9_./+-]+$ && $("$JAVA17_HOME/bin/javac" -version) == "javac 17."* ]] ||
        die "Set JAVA17_HOME to a JDK 17 installation"
    local user
    for user in ticketing ticketing-build; do
        id "$user" >/dev/null 2>&1 || useradd -r -U -M -d /var/lib/"$user" -s /sbin/nologin "$user"
        [[ $(id -u "$user") != 0 && $(id -gn "$user") == "$user" ]] || die "Unexpected account $user"
    done
    install -d -m 0755 "$app" "$web" "$web/releases"
    install -d -m 0700 "$cache"
    install -d -m 0750 -g ticketing "$etc"
    install -d -m 0700 -o ticketing -g ticketing /var/lib/ticketing
    install -d -m 0700 -o ticketing-build -g ticketing-build /var/lib/ticketing-build
}

fetch_source() {
    local repo=$1 branch=$2 dir=$3
    git check-ref-format "refs/heads/$branch" || die "Invalid branch"
    if [[ ! -d $dir ]]; then
        git clone --quiet --bare --depth=1 --single-branch --branch "$branch" -- "$repo" "$dir"
    else
        [[ $(git --git-dir="$dir" remote get-url origin) == "$repo" ]] ||
            die "Repository changed. Review the cached clone at $dir"
        git --git-dir="$dir" fetch --quiet --depth=1 --no-tags origin \
            "+refs/heads/$branch:refs/heads/$branch"
    fi
    git --git-dir="$dir" rev-parse --verify "refs/heads/$branch^{commit}"
}

builder() {
    runuser -u ticketing-build -- env -i HOME=/var/lib/ticketing-build \
        JAVA_HOME="$JAVA17_HOME" PATH="$JAVA17_HOME/bin:$PATH" LANG=C.UTF-8 \
        VITE_API_BASE_URL=/api VITE_WS_URL= VITE_USE_MOCK=false "$@" 9>&-
}

build_sources() {
    log "Fetching GitHub sources"
    if [[ -n ${GITHUB_TOKEN_FILE:-} ]]; then
        [[ $GITHUB_TOKEN_FILE == /* && -s $GITHUB_TOKEN_FILE &&
            $(stat -Lc '%u:%a' "$GITHUB_TOKEN_FILE") =~ ^0:(400|600)$ ]] ||
            die "Use an absolute root-owned token file with mode 400 or 600"
        cat > "$work/askpass" <<'ASK'
#!/bin/sh
case "$1" in
    *"https://github.com'"*|*"https://x-access-token@github.com'"*) cat "$GITHUB_TOKEN_FILE" ;;
    *) exit 1 ;;
esac
ASK
        chmod 700 "$work/askpass"
        export GIT_ASKPASS="$work/askpass" GIT_TERMINAL_PROMPT=0
        export GIT_CONFIG_COUNT=2 GIT_CONFIG_KEY_0=credential.username GIT_CONFIG_VALUE_0=x-access-token
        export GIT_CONFIG_KEY_1=credential.helper GIT_CONFIG_VALUE_1=''
    fi
    api_sha=$(fetch_source "$api_repo" "${API_BRANCH:-master}" "$cache/api.git")
    web_sha=$(fetch_source "$web_repo" "${WEB_BRANCH:-master}" "$cache/web.git")
    echo "Spring Boot $api_sha / React $web_sha"
    dist=$web/releases/$web_sha
    if [[ ! -s $app/$api_sha.jar ]]; then
        log "Building Spring Boot as ticketing-build"
        install -d -o ticketing-build -m 0700 "$work/api"
        git --git-dir="$cache/api.git" archive "$api_sha" | builder tar -xf - -C "$work/api"
        (cd "$work/api"; builder sh ./mvnw -B -ntp -DskipTests clean package)
        local jars=("$work"/api/target/ticketing-springboot-app-*.jar)
        [[ ${#jars[@]} == 1 && -f ${jars[0]} && ! -L ${jars[0]} ]] || die "Missing or ambiguous Boot JAR"
        unzip -tq "${jars[0]}"
        unzip -p "${jars[0]}" META-INF/MANIFEST.MF | grep 'Start-Class: org.mapnaom.ticketingspringbootapp.'
        install -m 0640 -g ticketing "${jars[0]}" "$app/$api_sha.jar.new"
        mv -Tf "$app/$api_sha.jar.new" "$app/$api_sha.jar"
    fi
    if [[ ! -s $dist/index.html ]]; then
        log "Building React as ticketing-build"
        install -d -o ticketing-build -m 0700 "$work/web"
        git --git-dir="$cache/web.git" archive "$web_sha" | builder tar -xf - -C "$work/web"
        (cd "$work/web"; builder npm ci --include=dev --no-audit --no-fund; builder npm run build)
        local out=$work/web/dist
        [[ -s $out/index.html && -d $out/assets && -z $(find "$out" ! -type f ! -type d -print -quit) ]] ||
            die "Unexpected React build output"
        local stage
        stage=$(mktemp -d "$web/releases/.stage.XXXXXX")
        cp -R "$out/." "$stage/"
        chmod -R u=rwX,go=rX "$stage"
        mv -T "$stage" "$dist"
    fi
    restorecon -RF "$web" "$app"
}

pg() { runuser -u postgres -- psql -X -qAt -v ON_ERROR_STOP=1 -d postgres "$@"; }
app_sql() {
    PGPASSWORD="$db_password" psql -X -qAt -v ON_ERROR_STOP=1 -w \
        -h 127.0.0.1 -U ticketing -d ticketing "$@"
}

database() {
    log "Configuring local PostgreSQL"
    local data=/var/lib/pgsql/data
    if [[ ! -s $data/PG_VERSION ]]; then
        [[ ! -e $envfile ]] || die "Database missing on an existing installation. Restore backups."
        postgresql-setup --initdb
    fi
    local hba=$data/pg_hba.conf rule='host ticketing ticketing 127.0.0.1/32 scram-sha-256'
    if ! grep -Fxq "$rule" "$hba"; then
        sed -i "1i$rule" "$hba"
        restorecon "$hba"
        if systemctl is-active --quiet postgresql; then systemctl reload postgresql; fi
    fi
    systemctl enable --now postgresql
    local role db_owner
    role=$(pg -c "SELECT rolname FROM pg_roles WHERE rolname='ticketing'")
    db_owner=$(pg -c "SELECT pg_get_userbyid(datdba) FROM pg_database WHERE datname='ticketing'")
    if [[ ! -e $envfile ]]; then
        [[ -z $role && -z $db_owner ]] || die "Existing database or role found. Restore $envfile first."
        (umask 077
         local password jwt
         password=$(openssl rand -hex 32)
         jwt=$(openssl rand -base64 32)
         cat > "$envfile.new" <<ENV
SPRING_PROFILES_ACTIVE=prod
SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5432/ticketing
SPRING_DATASOURCE_USERNAME=ticketing
SPRING_DATASOURCE_PASSWORD=$password
TICKETING_JWT_SECRET=$jwt
TICKETING_CORS_ALLOWED_ORIGINS=https://$ip
TICKETING_SEED_ENABLED=false
SERVER_FORWARD_HEADERS_STRATEGY=framework
TICKETING_STORAGE_CONFIG=$etc/storage.xml
ENV
         mv "$envfile.new" "$envfile")
    fi
    chmod 600 "$envfile"
    db_password=$(sed -n 's/^SPRING_DATASOURCE_PASSWORD=//p' "$envfile")
    [[ $db_password =~ ^[0-9a-f]{64}$ ]] || die "Unexpected database password in $envfile"
    if [[ -z $role ]]; then
        pg <<SQL
SET password_encryption = 'scram-sha-256';
CREATE ROLE ticketing LOGIN PASSWORD '$db_password';
SQL
    fi
    if [[ -z $db_owner ]]; then
        [[ ! -e $etc/deployed ]] || die "Missing database. Restore backups."
        pg -c 'CREATE DATABASE ticketing OWNER ticketing'
    elif [[ $db_owner != ticketing ]]; then
        die "Unexpected ticketing database owner"
    fi
    app_sql -c 'SELECT 1' >/dev/null
    if [[ ! -e $etc/storage.xml ]]; then
        echo '<storage><root>/var/lib/ticketing</root></storage>' > "$etc/storage.xml.new"
        mv "$etc/storage.xml.new" "$etc/storage.xml"
    fi
    restorecon -R "$etc"
    restorecon /var/lib/ticketing
}

api_ready() {
    local status
    status=$(curl --noproxy '*' -s --max-time 4 -o "$work/response" -w '%{http_code}' "$@") &&
        [[ $status == 401 ]] && grep -q '"/auth/me"' "$work/response"
}

backend() {
    log "Starting the production API and waiting for Flyway"
    cat > "$work/ticketing-backend.service" <<SERVICE
[Unit]
Description=Ticketing Spring Boot API
After=network.target postgresql.service
Wants=postgresql.service

[Service]
Type=exec
User=ticketing
Group=ticketing
WorkingDirectory=$app
EnvironmentFile=$envfile
ExecStart=$JAVA17_HOME/bin/java -XX:+ExitOnOutOfMemoryError -jar $app/app.jar --server.address=127.0.0.1 --server.port=8089
Restart=on-failure
RestartSec=10
TimeoutStopSec=45
SuccessExitStatus=143
UMask=0077
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true
ReadWritePaths=/var/lib/ticketing
CapabilityBoundingSet=

[Install]
WantedBy=multi-user.target
SERVICE
    publish "$work/ticketing-backend.service" "$unit" 644
    if [[ $(readlink "$app/app.jar" || :) != "$api_sha.jar" ]]; then
        ln -sfn "$api_sha.jar" "$app/app.jar.new"
        mv -Tf "$app/app.jar.new" "$app/app.jar"
    fi
    local signature
    signature=$(sha256sum "$unit" "$envfile" "$etc/storage.xml" "$app/$api_sha.jar" | sha256sum)
    systemctl daemon-reload
    systemctl enable ticketing-backend
    if [[ ! -f $etc/deployed || $(cat "$etc/deployed") != "$signature" ]]; then
        systemctl restart ticketing-backend
    else
        systemctl start ticketing-backend
    fi
    for ((i=0; i<120; i++)); do
        if systemctl is-active --quiet ticketing-backend &&
            api_ready http://127.0.0.1:8089/api/auth/me; then
            echo "$signature" > "$etc/deployed"
            return
        fi
        sleep 2
    done
    die "API startup timed out. Check journalctl -u ticketing-backend -n 100 before retrying"
}

bootstrap_admin() {
    local initial=$etc/initial-admin-password hash
    [[ ! -e $etc/admin-initialized ]] || return 0
    local empty
    empty=$(app_sql -c 'SELECT NOT EXISTS (SELECT FROM users)')
    if [[ $empty == f ]]; then
        touch "$etc/admin-initialized"
        return
    fi
    [[ $empty == t ]] || die "Could not check the users table"
    log "Provisioning first administrator on empty database"
    if [[ ! -e $initial ]]; then
        (umask 077; openssl rand -hex 20 > "$initial.new"; mv "$initial.new" "$initial")
    fi
    [[ -s $initial ]] || die "Empty initial password file"
    hash=$(htpasswd -niBC 12 admin < "$initial")
    hash=${hash#admin:}
    [[ $hash =~ ^\$2[aby]\$12\$[./0-9A-Za-z]{53}$ ]] || die "Unexpected BCrypt hash"
    app_sql <<SQL
BEGIN;
LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE;
WITH first_user AS (
    INSERT INTO users (username, full_name, email, password, role, active, created_at)
    SELECT 'admin', 'Administrator', 'admin@example.invalid', '$hash', 'ADMIN', true, now()
    WHERE NOT EXISTS (SELECT FROM users)
    RETURNING id
)
INSERT INTO role_permissions(role, permission_key)
SELECT 'ADMIN', permission_key FROM permission_catalogue, first_user
ON CONFLICT DO NOTHING;
COMMIT;
SQL
    touch "$etc/admin-initialized"
}

firewall() {
    if ! systemctl is-active --quiet firewalld; then
        # Preserve nonstandard SSH on a fresh machine, including sudo sessions.
        local port
        firewall-offline-cmd --add-service=ssh
        while read -r port; do
            if [[ $port =~ ^[0-9]+$ && $port != 22 ]]; then
                firewall-offline-cmd --add-port="$port/tcp"
            fi
        done < <(ss -H -ltnp | awk '/"sshd"/ {sub(/.*:/,"",$4); print $4}' | sort -u)
        systemctl start firewalld
    fi
    systemctl enable firewalld
    local zone service
    zone=${FIREWALL_ZONE:-$(firewall-cmd --get-default-zone)}
    for service in http https; do
        firewall-cmd --quiet --zone="$zone" --query-service="$service" ||
            firewall-cmd --zone="$zone" --add-service="$service"
        firewall-cmd --quiet --permanent --zone="$zone" --query-service="$service" ||
            firewall-cmd --permanent --zone="$zone" --add-service="$service"
    done
}

render_site() {
    cat <<NGINX
server {
    listen 80;
    server_name $ip;
    location ^~ /.well-known/acme-challenge/ { root $web/acme; }
    location / { return 308 https://$ip\$request_uri; }
}
NGINX
    [[ -n ${cert:-} ]] || return 0
    cat <<NGINX
map \$http_upgrade \$ticketing_connection {
    default upgrade;
    '' close;
}
server {
    listen 443 ssl;
    server_name $ip;
    ssl_certificate $cert;
    ssl_certificate_key $key;
    ssl_protocols TLSv1.2 TLSv1.3;
    root $web/current;
NGINX
    cat <<'NGINX'
    index index.html;
    server_tokens off;
    client_max_body_size 51m;
    add_header X-Content-Type-Options nosniff always;
    add_header X-Frame-Options SAMEORIGIN always;
    location = /index.html { expires -1; try_files $uri =404; }
    location ^~ /assets/ { try_files $uri =404; }
    location / { try_files $uri $uri/ /index.html; }
    location = /api { return 308 /api/$is_args$args; }
    location ^~ /api/ {
        proxy_pass http://127.0.0.1:8089;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection $ticketing_connection;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header X-Forwarded-Proto https;
        proxy_set_header X-Forwarded-Host $host;
        proxy_set_header X-Forwarded-Port 443;
        proxy_set_header X-Forwarded-Prefix "";
        proxy_set_header X-Forwarded-Ssl "";
        proxy_set_header Forwarded "";
        proxy_connect_timeout 5s;
        proxy_read_timeout 3600s;
    }
}
NGINX
}

apply_site() {
    render_site > "$work/site"
    local changed=false
    rm -f "$work/site.old"
    if ! cmp -s "$work/site" "$site"; then
        changed=true
        if [[ -f $site ]]; then cp "$site" "$work/site.old"; fi
        publish "$work/site" "$site" 644
    fi
    if ! nginx -t; then
        if [[ $changed == true ]]; then
            if [[ -f $work/site.old ]]; then publish "$work/site.old" "$site" 644
            else rm -f "$site"; fi
        fi
        die "Nginx configuration check failed"
    fi
    systemctl enable --now nginx
    local signature
    signature=$(sha256sum "$site" ${cert:+"$cert"} | sha256sum)
    if [[ ! -f $etc/nginx-loaded || $(cat "$etc/nginx-loaded") != "$signature" ]]; then
        systemctl reload nginx
        echo "$signature" > "$etc/nginx-loaded"
    fi
}

tls() {
    local live=/etc/letsencrypt/live/$ip
    cert=''
    if [[ -n ${ACME_EMAIL:-} || -f $live/fullchain.pem ]]; then
        if ! command -v certbot >/dev/null; then
            dnf -y install epel-release
            dnf -y --enablerepo=crb install certbot
        fi
        install -d -m 755 /etc/letsencrypt/renewal-hooks/deploy
        printf '%s\n' '#!/bin/sh' 'nginx -t && systemctl reload nginx' > "$work/reload"
        publish "$work/reload" /etc/letsencrypt/renewal-hooks/deploy/ticketing.sh 755
        if [[ ! -f $live/fullchain.pem ]]; then
            if [[ ! -f $site ]]; then apply_site; fi
            certbot certonly --non-interactive --agree-tos --email "$ACME_EMAIL" \
                --webroot -w "$web/acme" --ip-address "$ip" --preferred-profile shortlived \
                --cert-name "$ip"
        fi
        cert=$live/fullchain.pem
        key=$live/privkey.pem
        systemctl enable --now certbot-renew.timer
    else
        cert=/etc/pki/tls/certs/ticketing.crt
        key=/etc/pki/tls/private/ticketing.key
        if [[ ! -s $key ]]; then
            [[ ! -e $cert ]] || die "Restore the missing TLS key"
            (umask 077; openssl genrsa -out "$key.new" 3072; mv "$key.new" "$key")
        fi
        if [[ ! -s $cert ]] || ! openssl x509 -in "$cert" -checkend 604800 -noout; then
            openssl req -new -x509 -sha256 -days 365 -key "$key" -subj "/CN=$ip" \
                -addext "subjectAltName=IP:$ip" -out "$cert.new"
            mv "$cert.new" "$cert"
        fi
        restorecon "$cert" "$key"
        echo "Self-signed certificate. Verify this fingerprint over SSH before trusting it:"
        openssl x509 -in "$cert" -noout -fingerprint -sha256
    fi
}

frontend() {
    log "Configuring Nginx, HTTPS and WebSocket forwarding"
    install -d -m 755 "$web/acme"
    if [[ $(readlink "$web/current" || :) != "$dist" ]]; then
        ln -sfn "$dist" "$web/current.new"
        mv -Tf "$web/current.new" "$web/current"
    fi
    restorecon -RF "$web"
    if selinuxenabled && ! getsebool httpd_can_network_connect | grep -q 'on$'; then
        setsebool -P httpd_can_network_connect on
    fi
    firewall
    tls
    apply_site
    local opts=(--noproxy '*' --connect-to "$ip:443:127.0.0.1:443")
    if [[ $cert == /etc/pki/* ]]; then opts+=(--cacert "$cert"); fi
    for ((i=0; i<15; i++)); do
        if curl -fsS --max-time 5 "${opts[@]}" "https://$ip/login" -o "$work/login" &&
            cmp -s "$work/login" "$dist/index.html" &&
            api_ready "${opts[@]}" "https://$ip/api/auth/me"; then
            return
        fi
        sleep 1
    done
    die "HTTPS smoke check failed. Check nginx and ticketing-backend logs"
}

main() {
    (( EUID == 0 )) || die "Run as root"
    # shellcheck source=/dev/null
    source /etc/os-release
    [[ $ID == almalinux && $VERSION_ID == 10.* && -d /run/systemd/system ]] ||
        die "Requires AlmaLinux 10 with systemd"
    cd /
    exec 9>/run/ticketing-deploy.lock
    flock -n 9 || die "Another deployment is running"
    work=$(mktemp -d /var/tmp/ticketing.XXXXXXXX)
    trap 'rm -rf -- "$work"' EXIT
    chmod 711 "$work"
    packages
    build_sources
    database
    backend
    bootstrap_admin
    frontend
    log "Local checks passed for https://$ip/"
    if [[ -f $etc/initial-admin-password ]]; then
        echo "Initial username admin. Read $etc/initial-admin-password as root, rotate the password and remove that file."
    fi
}

main "$@"
