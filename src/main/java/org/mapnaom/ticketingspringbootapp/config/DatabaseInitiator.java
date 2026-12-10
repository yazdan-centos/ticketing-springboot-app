package org.mapnaom.ticketingspringbootapp.config;

import java.time.Instant;
import java.time.LocalDate;

import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.entity.RolePermission;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.SlaLevel;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import org.mapnaom.ticketingspringbootapp.repository.CategoryRepository;
import org.mapnaom.ticketingspringbootapp.repository.ContractRepository;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.repository.RolePermissionRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ticketing.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DatabaseInitiator implements CommandLineRunner {
    private final CategoryRepository categories;
    private final CustomerRepository customers;
    private final ContractRepository contracts;
    private final UserRepository users;
    private final TicketRepository tickets;
    private final RolePermissionRepository rolePermissions;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(String... args) {
        jdbc.execute("LOCK TABLE categories, customers, contracts, users, tickets, role_permissions IN SHARE ROW EXCLUSIVE MODE");
        if (rolePermissions.count() == 0) {
            seedRolePermissions();
        }
        if (categories.count() != 0 || customers.count() != 0 || contracts.count() != 0
                || users.count() != 0 || tickets.count() != 0) {
            log.info("Skipping initial ticketing data because the database contains application records");
            return;
        }

        // PostgreSQL identity allocation can advance even after a rolled-back insert.
        // Restart only on empty, locked tables so generated IDs match the fixture.
        for (String table : new String[]{"categories", "customers", "contracts", "users", "tickets"}) {
            jdbc.execute("ALTER TABLE " + table + " ALTER COLUMN id RESTART WITH 1");
        }

        Category technical = categories.save(new Category("پشتیبانی فنی", "مشکلات فنی و عملکردی سامانه‌ها", true));
        Category billing = categories.save(new Category("مالی و صورتحساب", "صورتحساب، فاکتور و گزارش‌های مالی", true));
        Category features = categories.save(new Category("درخواست ویژگی جدید", "پیشنهاد و درخواست قابلیت‌های جدید", true));
        Category bugs = categories.save(new Category("گزارش خطا", "خطاهای نرم‌افزاری و رفتارهای ناخواسته", true));
        Category training = categories.save(new Category("آموزش و راهنمایی", "آموزش کاربران و مستندات", true));
        Category security = categories.save(new Category("امنیت و دسترسی", "مدیریت دسترسی، گذرواژه و امنیت", true));

        Customer pars = customers.save(new Customer("شرکت فناوران پارس", "علی رضایی", "02188112233",
                "info@parsfanavaran.example.com", "تهران، خیابان ولیعصر، پلاک ۱۲۰", true, Instant.parse("2026-02-10T09:00:00Z")));
        Customer bank = customers.save(new Customer("بانک آینده‌سازان", "مریم احمدی", "02122334455",
                "it@ayandehsazan.example.com", "تهران، میدان آرژانتین، برج آینده", true, Instant.parse("2026-03-01T09:00:00Z")));
        Customer alborz = customers.save(new Customer("گروه صنعتی البرز", "حسین کریمی", "02633445566",
                "support@alborz-group.example.com", "کرج، شهرک صنعتی البرز", true, Instant.parse("2026-04-12T09:00:00Z")));
        Customer sepehr = customers.save(new Customer("داروسازی سپهر", "نرگس موسوی", "03136677889",
                "it@sepehr-pharma.example.com", "اصفهان، شهرک علمی تحقیقاتی", true, Instant.parse("2025-01-20T09:00:00Z")));
        Customer ofogh = customers.save(new Customer("فروشگاه‌های زنجیره‌ای افق", "رضا نظری", "05138990011",
                "info@ofogstores.example.com", "مشهد، بلوار وکیل‌آباد", false, Instant.parse("2025-06-05T09:00:00Z")));

        Contract parsSupport = contracts.save(new Contract("CT-1405-001", "قرارداد پشتیبانی نرم‌افزار جامع", pars,
                LocalDate.parse("2026-03-21"), LocalDate.parse("2027-03-20"), SlaLevel.PREMIUM,
                ContractStatus.ACTIVE, Instant.parse("2026-03-15T09:00:00Z")));
        Contract bankSupport = contracts.save(new Contract("CT-1405-002", "پشتیبانی سامانه بانکداری الکترونیک", bank,
                LocalDate.parse("2026-05-22"), LocalDate.parse("2027-05-21"), SlaLevel.PREMIUM,
                ContractStatus.ACTIVE, Instant.parse("2026-05-10T09:00:00Z")));
        Contract portal = contracts.save(new Contract("CT-1405-003", "نگهداری و توسعه پورتال سازمانی", alborz,
                LocalDate.parse("2026-06-22"), LocalDate.parse("2027-06-21"), SlaLevel.STANDARD,
                ContractStatus.ACTIVE, Instant.parse("2026-06-12T09:00:00Z")));
        contracts.save(new Contract("CT-1404-010", "پشتیبانی سامانه انبار", sepehr,
                LocalDate.parse("2025-03-21"), LocalDate.parse("2026-03-20"), SlaLevel.BASIC,
                ContractStatus.EXPIRED, Instant.parse("2025-03-10T09:00:00Z")));
        contracts.save(new Contract("CT-1405-005", "پشتیبانی نرم‌افزار فروشگاهی", ofogh,
                LocalDate.parse("2026-04-21"), LocalDate.parse("2027-04-20"), SlaLevel.BASIC,
                ContractStatus.SUSPENDED, Instant.parse("2026-04-15T09:00:00Z")));
        Contract roundTheClock = contracts.save(new Contract("CT-1405-006", "خدمات پشتیبانی ۲۴ ساعته", pars,
                LocalDate.parse("2026-09-23"), LocalDate.parse("2027-09-22"), SlaLevel.PREMIUM,
                ContractStatus.ACTIVE, Instant.parse("2026-09-18T09:00:00Z")));

        Instant accountCreated = Instant.parse("2026-01-15T09:00:00Z");
        users.save(new User("admin", passwords.encode("admin123"), "امیرحسین صادقی", Role.ADMIN,
                null, "09121110001", true, "admin@ticketing.example.com", accountCreated));
        User manager = users.save(new User("manager", passwords.encode("manager123"), "مهدی کاظمی", Role.MANAGER,
                null, "09121110002", true, "manager@ticketing.example.com", accountCreated));
        User expert = users.save(new User("expert", passwords.encode("expert123"), "زهرا حسینی", Role.EXPERT,
                null, "09121110003", true, "expert@ticketing.example.com", accountCreated));
        User expert2 = users.save(new User("expert2", passwords.encode("expert123"), "پیمان جلالی", Role.EXPERT,
                null, "09121110004", true, "expert2@ticketing.example.com", accountCreated));
        User customer = users.save(new User("customer", passwords.encode("customer123"), "علی رضایی", Role.CUSTOMER,
                pars, "09121110005", true, "customer@ticketing.example.com", accountCreated));
        User customer2 = users.save(new User("customer2", passwords.encode("customer123"), "مریم احمدی", Role.CUSTOMER,
                bank, "09121110006", true, "customer2@ticketing.example.com", accountCreated));
        User customer3 = users.save(new User("customer3", passwords.encode("customer123"), "حسین کریمی", Role.CUSTOMER,
                alborz, "09121110007", true, "customer3@ticketing.example.com", accountCreated));

        tickets.save(new Ticket("TKT-1001", "خطا در ورود به پنل کاربری",
                "پس از وارد کردن نام کاربری و گذرواژه، صفحه بدون پیام خاصی دوباره به صفحه ورود برمی‌گردد.",
                TicketStatus.OPEN, TicketPriority.HIGH, bugs, pars, parsSupport, null, customer,
                Instant.parse("2026-12-05T08:30:00Z"), Instant.parse("2026-12-05T08:30:00Z")));
        tickets.save(new Ticket("TKT-1002", "عدم نمایش صورتحساب ماه آذر",
                "صورتحساب آذرماه در بخش مالی نمایش داده نمی‌شود و فقط ماه‌های قبل در دسترس است.",
                TicketStatus.IN_PROGRESS, TicketPriority.MEDIUM, billing, bank, bankSupport, expert, customer2,
                Instant.parse("2026-12-03T10:15:00Z"), Instant.parse("2026-12-04T11:20:00Z")));
        tickets.save(new Ticket("TKT-1003", "درخواست افزودن خروجی اکسل به گزارش‌ها",
                "لطفاً امکان دریافت خروجی اکسل برای گزارش فروش ماهانه اضافه شود.",
                TicketStatus.OPEN, TicketPriority.LOW, features, pars, parsSupport, null, customer,
                Instant.parse("2026-12-04T13:00:00Z"), Instant.parse("2026-12-04T13:00:00Z")));
        tickets.save(new Ticket("TKT-1004", "کندی شدید در بارگذاری داشبورد",
                "بارگذاری داشبورد مدیریتی بیش از ۴۰ ثانیه طول می‌کشد و گاهی با خطای زمان‌سنج مواجه می‌شویم.",
                TicketStatus.IN_PROGRESS, TicketPriority.URGENT, technical, alborz, portal, expert2, customer3,
                Instant.parse("2026-12-02T09:00:00Z"), Instant.parse("2026-12-06T09:40:00Z")));
        tickets.save(new Ticket("TKT-1005", "نیاز به آموزش ماژول انبار",
                "برای کارکنان جدید انبار یک جلسه آموزشی آنلاین نیاز داریم.",
                TicketStatus.WAITING_CUSTOMER, TicketPriority.LOW, training, sepehr, null, expert, manager,
                Instant.parse("2026-11-28T11:00:00Z"), Instant.parse("2026-12-01T15:10:00Z")));
        tickets.save(new Ticket("TKT-1006", "بازنشانی گذرواژه کاربران سازمان",
                "گذرواژه سه نفر از همکاران واحد مالی نیاز به بازنشانی دارد.",
                TicketStatus.RESOLVED, TicketPriority.MEDIUM, security, bank, bankSupport, expert2, customer2,
                Instant.parse("2026-11-25T14:20:00Z"), Instant.parse("2026-11-26T09:05:00Z")));
        tickets.save(new Ticket("TKT-1007", "خطای ۵۰۰ هنگام ثبت فاکتور",
                "هنگام ثبت فاکتورهای با بیش از ۵۰ ردیف، سامانه خطای داخلی سرور برمی‌گرداند.",
                TicketStatus.RESOLVED, TicketPriority.URGENT, bugs, alborz, portal, expert, customer3,
                Instant.parse("2026-11-20T08:10:00Z"), Instant.parse("2026-11-22T16:45:00Z")));
        tickets.save(new Ticket("TKT-1008", "تغییر سطح دسترسی کاربران",
                "دو نفر از کاربران بخش فروش باید دسترسی گزارش‌گیری داشته باشند.",
                TicketStatus.CLOSED, TicketPriority.MEDIUM, security, pars, parsSupport, expert2, customer,
                Instant.parse("2026-11-10T10:30:00Z"), Instant.parse("2026-11-12T12:00:00Z")));
        tickets.save(new Ticket("TKT-1009", "مغایرت گزارش مالی با داده‌های ثبت‌شده",
                "جمع کل گزارش مالی با مجموع فاکتورهای ثبت‌شده در سامانه مطابقت ندارد.",
                TicketStatus.OPEN, TicketPriority.HIGH, billing, bank, bankSupport, null, customer2,
                Instant.parse("2026-12-06T09:15:00Z"), Instant.parse("2026-12-06T09:15:00Z")));
        tickets.save(new Ticket("TKT-1010", "درخواست پوسته تیره برای رابط کاربری",
                "کاربران شیفت شب درخواست حالت تیره برای کاهش خستگی چشم دارند.",
                TicketStatus.OPEN, TicketPriority.LOW, features, alborz, portal, null, customer3,
                Instant.parse("2026-11-30T17:00:00Z"), Instant.parse("2026-11-30T17:00:00Z")));
        tickets.save(new Ticket("TKT-1011", "مشکل همگام‌سازی با سرور مرکزی",
                "اطلاعات شعب هر شب با تأخیر چندساعته به سرور مرکزی منتقل می‌شود.",
                TicketStatus.IN_PROGRESS, TicketPriority.HIGH, technical, pars, roundTheClock, expert, customer,
                Instant.parse("2026-12-01T12:40:00Z"), Instant.parse("2026-12-05T10:00:00Z")));
        tickets.save(new Ticket("TKT-1012", "راهنمای استفاده از API سامانه",
                "مستندات اتصال به API برای تیم توسعه ما ارسال شود.",
                TicketStatus.CLOSED, TicketPriority.LOW, training, bank, bankSupport, expert2, customer2,
                Instant.parse("2026-10-15T09:30:00Z"), Instant.parse("2026-10-17T13:15:00Z")));
        tickets.save(new Ticket("TKT-1013", "درخواست گزارش امنیتی فصلی",
                "گزارش ارزیابی امنیتی فصل پاییز را برای ارائه به حراست نیاز داریم.",
                TicketStatus.WAITING_CUSTOMER, TicketPriority.MEDIUM, security, alborz, portal, expert, customer3,
                Instant.parse("2026-11-18T15:00:00Z"), Instant.parse("2026-11-24T10:30:00Z")));
        tickets.save(new Ticket("TKT-1014", "خطا در چاپ فاکتور از مرورگر",
                "هنگام چاپ فاکتور، ستون مبلغ از صفحه بیرون می‌زند و بریده می‌شود.",
                TicketStatus.OPEN, TicketPriority.MEDIUM, bugs, pars, parsSupport, null, customer,
                Instant.parse("2026-12-06T16:45:00Z"), Instant.parse("2026-12-06T16:45:00Z")));
    }

    private void seedRolePermissions() {
        savePermissions(Role.ADMIN,
                "dashboard.view", "tickets.view", "tickets.viewAll", "tickets.create",
                "tickets.edit", "tickets.delete", "tickets.assign", "tickets.changeStatus",
                "tickets.comment", "tickets.internalNotes", "users.view", "users.manage",
                "customers.view", "customers.manage", "contracts.view", "contracts.manage",
                "categories.view", "categories.manage", "permissions.manage");
        savePermissions(Role.MANAGER,
                "dashboard.view", "tickets.view", "tickets.viewAll", "tickets.create",
                "tickets.edit", "tickets.assign", "tickets.changeStatus", "tickets.comment",
                "tickets.internalNotes", "users.view", "customers.view", "customers.manage",
                "contracts.view", "contracts.manage", "categories.view");
        savePermissions(Role.EXPERT,
                "dashboard.view", "tickets.view", "tickets.edit", "tickets.changeStatus",
                "tickets.comment", "tickets.internalNotes", "customers.view", "contracts.view");
        savePermissions(Role.CUSTOMER,
                "dashboard.view", "tickets.view", "tickets.create", "tickets.comment");
    }

    private void savePermissions(Role role, String... keys) {
        for (String key : keys) {
            RolePermission permission = new RolePermission();
            permission.setRole(role);
            permission.setPermissionKey(key);
            rolePermissions.save(permission);
        }
    }
}
