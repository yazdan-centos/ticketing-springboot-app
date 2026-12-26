# Deploy the ticketing application on AlmaLinux 10

[`deploy-almalinux10.sh`](../deploy-almalinux10.sh) targets a **fresh, dedicated AlmaLinux 10 host** running systemd at **141.11.32.30**. It installs PostgreSQL locally, builds both apps from GitHub and serves them at `https://141.11.32.30/`. Use this script on its own. The older frontend deployment kit manages some of the same files.

| Component | Source | Default branch |
|---|---|---|
| Spring Boot | [yazdan-centos/ticketing-springboot-app](https://github.com/yazdan-centos/ticketing-springboot-app) | `master` |
| React | [yazdan-centos/ticketing-app](https://github.com/yazdan-centos/ticketing-app) | `master` |

## Prepare the server

Allow inbound TCP 80 and 443 in the hosting provider's firewall. Keep SSH available. Do not expose 5432 or 8089. The host needs outbound access to package mirrors, GitHub, Amazon Corretto, Maven Central and npm. The script installs dependencies through DNF, including [Corretto 17](https://docs.aws.amazon.com/corretto/latest/corretto-17-ug/generic-linux-install.html), and builds with the Maven wrapper and npm lockfile. Run tests in CI before deployment. The production build skips Maven tests to keep tests away from the production database.

The script enables firewalld and adds HTTP and HTTPS in the default zone. Set `FIREWALL_ZONE` if the public interface uses another zone. On hosts with an inactive firewall it also enables SSH and allows detected SSH listener ports. Review custom SSH and firewall setups before starting. On SELinux systems it enables `httpd_can_network_connect` for the reverse proxy.

From PowerShell in the Spring Boot repository, copy only the script. Substitute your SSH account if direct root SSH is disabled, then run it as root using sudo.

```powershell
scp .\deploy-almalinux10.sh root@141.11.32.30:/root/
ssh root@141.11.32.30
```

## Run on the server

The backend is private. For interactive HTTPS access, enter your GitHub username and a fine-grained token with read-only **Contents** access to the backend when Git prompts for a password. Do not paste the token into a repository URL or command line.

```bash
bash /root/deploy-almalinux10.sh
```

For unattended reruns, you can instead store a token in a root-only file. Run the following in a root Bash shell once.

```bash
read -rsp 'GitHub read-only token: ' token
echo
(umask 077; printf '%s\n' "$token" > /root/ticketing.github-token)
unset token
chmod 600 /root/ticketing.github-token
```

Use the same command for the first deployment and updates.

```bash
GITHUB_TOKEN_FILE=/root/ticketing.github-token bash /root/deploy-almalinux10.sh
```

Alternatively, configure a read-only SSH deploy key and verified GitHub host key for root, then set `API_REPO=git@github.com:yazdan-centos/ticketing-springboot-app.git`. The overrides are `API_REPO`, `WEB_REPO`, `API_BRANCH`, `WEB_BRANCH`, and `JAVA17_HOME`. Reuse your overrides on every run. Only use trusted repositories and branches. A change to a cached remote URL stops deployment for review.

## HTTPS

By default the script generates a self-signed certificate with the IP address in its subject alternative names. Browsers will warn. Verify its SHA-256 fingerprint over SSH and trust it explicitly before entering credentials. Rerunning within seven days of expiry reissues this certificate. For public access prefer a trusted certificate.

To request a [Let's Encrypt IP certificate](https://letsencrypt.org/2026/03/11/shorter-certs-certbot), replace the example email and use the following command on the first run or later. This opts into the ACME terms, installs Certbot from EPEL and enables automatic renewal. The IP must route directly to this server on port 80. Leave port 80 open for renewals.

```bash
ACME_EMAIL=ops@example.org GITHUB_TOKEN_FILE=/root/ticketing.github-token bash /root/deploy-almalinux10.sh
systemctl status certbot-renew.timer
certbot renew --dry-run
```

The script reuses the issued certificate on subsequent runs even if you omit `ACME_EMAIL`. Monitor the renewal timer because these certificates have short lifetimes.

## First sign-in and checks

On an empty database, the script creates `admin` with a random password and the ADMIN permission catalogue. The production profile disables demo seeding. Read the initial password over SSH.

```bash
cat /etc/ticketing/initial-admin-password
```

Sign in, change the administrator email and password, confirm the new password works, then delete the initial password file. Reruns preserve existing users, passwords and permissions.

```bash
systemctl status ticketing-backend nginx postgresql --no-pager
journalctl -u ticketing-backend -n 100 --no-pager
nginx -t
```

The script checks React's `/login` route and the expected unauthenticated JSON 401 at `/api/auth/me` through local HTTPS. Check external connectivity from another machine and verify login, a file upload and WebSocket notifications at `/api/ws`. Local checks cannot detect a provider firewall or routing problem.

## Updates and recovery

Back up the database, `/etc/ticketing`, and `/var/lib/ticketing` together before upgrading. Include TLS keys and certificates in protected backups. Stop writers during backup. See [migration and recovery guidance](../README.md#integrity-upgrade-and-recovery) for legacy databases. This script assumes a new server or a previous deployment by this script.

Rerun the same deployment command during a maintenance window. A lock blocks simultaneous runs. Git fetches branch heads into `/var/cache/ticketing`. Builds run as `ticketing-build`. Previously built commits are reused. The API restarts when the JAR, systemd unit or configuration changes. Flyway applies pending migrations at startup. The React release switches after API startup. PostgreSQL and uploads remain outside both source checkouts.

| Path | Purpose |
|---|---|
| `/etc/ticketing/backend.env` | Root-only database credentials, JWT signing key and production environment |
| `/etc/ticketing/storage.xml` | Persistent upload root |
| `/var/lib/ticketing` | Ticket attachments and contract scans |
| `/opt/ticketing/app.jar` | Symlink to the deployed backend commit |
| `/var/www/ticketing/current` | Symlink to the deployed React build |
| `/etc/nginx/conf.d/ticketing.conf` | Managed IP virtual host, SPA routes, API and WebSocket proxy |
| `/etc/systemd/system/ticketing-backend.service` | Managed production service |

The script keeps previous releases and build caches. Monitor disk usage. If a deployment fails, inspect the logs and correct the cause before rerunning. There is no automatic database rollback. A migration failure can require restoring the matching database, files and application versions. Do not delete the environment file or initialize a replacement database to recover an existing deployment.
