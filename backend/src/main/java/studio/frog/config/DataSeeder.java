package studio.frog.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import studio.frog.domain.*;
import studio.frog.domain.Enums.*;
import studio.frog.repo.*;

/**
 * Creates the first admin from ADMIN_EMAIL / ADMIN_PASSWORD, and, when SEED_DEMO=true, a demo analyst
 * and clients with 90 days of numbers so the dashboards have something to show. Never enable demo
 * seeding on a production database.
 */
@Component
public class DataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final FrogProperties props;
    private final AppUserRepository users;
    private final ContentItemRepository content;
    private final MetricSnapshotRepository snapshots;
    private final AnalystNoteRepository notes;
    private final PasswordEncoder encoder;
    private final String demoPassword;

    public DataSeeder(FrogProperties props, AppUserRepository users, ContentItemRepository content, MetricSnapshotRepository snapshots,
                      AnalystNoteRepository notes, PasswordEncoder encoder, @Value("${DEMO_PASSWORD:frog-demo-2026}") String demoPassword) {
        this.props = props;
        this.users = users;
        this.content = content;
        this.snapshots = snapshots;
        this.notes = notes;
        this.encoder = encoder;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        FrogProperties.Bootstrap b = props.bootstrap();
        if (notBlank(b.adminEmail()) && notBlank(b.adminPassword()) && !users.existsByEmailIgnoreCase(b.adminEmail())) {
            if (b.adminPassword().length() < 10) throw new IllegalStateException("ADMIN_PASSWORD must be at least 10 characters");
            user(b.adminEmail(), b.adminName(), Role.ADMIN, b.adminPassword(), null, null);
            log.info("Created admin account {}", b.adminEmail());
        }
        if (users.countByRole(Role.ADMIN) == 0)
            log.warn("No admin account exists. Set ADMIN_EMAIL and ADMIN_PASSWORD and restart to create one.");
        if (b.seedDemo() && !users.existsByEmailIgnoreCase("analyst@demo.frogstudios.in")) seedDemo();
    }

    private void seedDemo() {
        log.warn("SEED_DEMO=true: creating demo accounts (password from DEMO_PASSWORD). Do not use this in production.");
        if (!users.existsByEmailIgnoreCase("admin@demo.frogstudios.in"))
            user("admin@demo.frogstudios.in", "Studio Admin", Role.ADMIN, demoPassword, null, null);
        AppUser analyst = user("analyst@demo.frogstudios.in", "Ananya Rao", Role.ANALYST, demoPassword, null, null);
        AppUser cafe = user("client@demo.frogstudios.in", "Rohan Mehta", Role.CLIENT, demoPassword, "Brewhouse Collective", "Food & Beverage");
        cafe.setAnalyst(analyst);
        AppUser saas = user("founder@demo.frogstudios.in", "Priya Nair", Role.CLIENT, demoPassword, "Ledgerly", "Technology & SaaS");
        saas.setAnalyst(analyst);

        Random rnd = new Random(7);
        LocalDate today = LocalDate.now();
        Object[][] cafeItems = {
                {"Monsoon menu launch reel", Platform.INSTAGRAM, Format.REEL, 82, 1.0, null},
                {"Barista behind-the-bar series", Platform.INSTAGRAM, Format.CAROUSEL, 64, 0.55, null},
                {"Founder story: why Hyderabad", Platform.YOUTUBE, Format.VIDEO, 58, 0.8, null},
                {"Weekend brunch offer ads", Platform.FACEBOOK, Format.AD, 45, 0.7, "Paid reach on families within 5 km will fill Saturday 10am–1pm."},
                {"Coffee-tasting community meetup", Platform.INSTAGRAM, Format.IDEA, 30, 0.35, "A monthly tasting event will grow repeat visits more than discounts."},
                {"Google reviews push", Platform.GOOGLE_ADS, Format.CAMPAIGN, 40, 0.25, "Asking for reviews at the table lifts Maps discovery."}};
        seedItems(cafe, analyst, cafeItems, rnd, today);
        Object[][] saasItems = {
                {"Product walkthrough video", Platform.YOUTUBE, Format.VIDEO, 75, 0.9, null},
                {"CFO pain-points carousel", Platform.LINKEDIN, Format.CAROUSEL, 60, 0.75, null},
                {"Founder POV posts", Platform.LINKEDIN, Format.POST, 88, 0.6, "Weekly founder posts will outperform company-page posts 3x."},
                {"Webinar: closing books in 3 days", Platform.WEBSITE, Format.CAMPAIGN, 35, 0.5, "A practical webinar will convert better than a free trial ad."},
                {"Retargeting ads", Platform.LINKEDIN, Format.AD, 50, 0.4, null}};
        seedItems(saas, analyst, saasItems, rnd, today);

        note(cafe, analyst, NoteKind.INSIGHT, "Reels are carrying the account",
                "Reels drove 71% of reach this month while carousels drove most saves. Keep one reel and one carousel a week; saves are the leading indicator for walk-ins.");
        note(cafe, analyst, NoteKind.RECOMMENDATION, "Shift 20% of ad budget to Saturday mornings",
                "Cost per lead is 38% lower on Saturday ads. We recommend moving weekday spend into Friday evening and Saturday morning slots.");
        note(saas, analyst, NoteKind.REPORT, "Monthly performance summary",
                "LinkedIn founder posts are the strongest channel by engagement rate. Webinar sign-ups are below target; we'll test a shorter landing page next sprint.");
        note(saas, analyst, NoteKind.ALERT, "Retargeting frequency is high",
                "Average frequency hit 7.2. Creative fatigue is likely, so we're rotating in two new ad variants this week.");
    }

    private void seedItems(AppUser client, AppUser analyst, Object[][] items, Random rnd, LocalDate today) {
        Verdict[] verdicts = {Verdict.WORKING, Verdict.WORKING, Verdict.TESTING, Verdict.NEEDS_WORK, Verdict.TESTING, Verdict.NOT_WORKING};
        for (int i = 0; i < items.length; i++) {
            Object[] it = items[i];
            ContentItem c = new ContentItem();
            c.setClient(client);
            c.setCreatedBy(analyst);
            c.setTitle((String) it[0]);
            c.setPlatform((Platform) it[1]);
            c.setFormat((Format) it[2]);
            c.setStatus(ContentStatus.LIVE);
            int age = (int) it[3];
            c.setPublishedOn(today.minusDays(age));
            c.setHypothesis((String) it[5]);
            c.setVerdict(verdicts[i % verdicts.length]);
            content.save(c);
            double strength = (double) it[4];
            boolean paid = c.getFormat() == Format.AD || c.getFormat() == Format.CAMPAIGN;
            long reach = 0, imp = 0, views = 0, likes = 0, comments = 0, shares = 0, saves = 0, clicks = 0, leads = 0;
            BigDecimal spend = BigDecimal.ZERO;
            for (int d = age; d >= 0; d -= 3) { // every 3 days, like a real analyst cadence
                int dayIndex = age - d;
                double decay = Math.exp(-dayIndex / (paid ? 60.0 : 14.0)) + (paid ? 0.4 : 0.06);
                long r = (long) ((900 + rnd.nextInt(700)) * strength * decay * 3);
                reach += r;
                imp += (long) (r * (1.3 + rnd.nextDouble() * 0.5));
                if (c.getFormat() == Format.REEL || c.getFormat() == Format.VIDEO) views += (long) (r * (0.9 + rnd.nextDouble()));
                likes += (long) (r * (0.035 + rnd.nextDouble() * 0.02) * strength);
                comments += (long) (r * 0.004 * strength);
                shares += (long) (r * 0.006 * strength);
                saves += (long) (r * (c.getFormat() == Format.CAROUSEL ? 0.02 : 0.006));
                clicks += (long) (r * (paid ? 0.018 : 0.006));
                leads += (long) Math.floor(r * (paid ? 0.0016 : 0.0003) + rnd.nextDouble());
                if (paid) spend = spend.add(BigDecimal.valueOf(Math.round(r * 0.9)));
                MetricSnapshot s = new MetricSnapshot();
                s.setContent(c);
                s.setCapturedOn(today.minusDays(d));
                s.setReach(reach); s.setImpressions(imp); s.setViews(views); s.setLikes(likes); s.setComments(comments);
                s.setShares(shares); s.setSaves(saves); s.setClicks(clicks); s.setLeads(leads); s.setSpend(spend);
                s.setRecordedBy(analyst);
                snapshots.save(s);
            }
        }
    }

    private void note(AppUser client, AppUser author, NoteKind kind, String title, String body) {
        AnalystNote n = new AnalystNote();
        n.setClient(client);
        n.setAuthor(author);
        n.setKind(kind);
        n.setTitle(title);
        n.setBody(body);
        notes.save(n);
    }

    private AppUser user(String email, String name, Role role, String password, String company, String industry) {
        AppUser u = new AppUser();
        u.setEmail(email.trim().toLowerCase());
        u.setFullName(name);
        u.setRole(role);
        u.setPasswordHash(encoder.encode(password));
        u.setCompanyName(company);
        u.setIndustry(industry);
        return users.save(u);
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
