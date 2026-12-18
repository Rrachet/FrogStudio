package studio.frog.dna;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import studio.frog.dna.DnaCatalog.Archetype;
import studio.frog.dna.DnaCatalog.Axis;
import studio.frog.dna.DnaCatalog.Industry;

/**
 * Rule-based Brand DNA engine. It is deterministic: the same inputs always give the same report.
 *
 * <p>Two outputs are produced. {@code publicReport} is the free report shown to the visitor.
 * {@code studioReport} holds the deeper drafts (architecture, positioning, roadmap) that are
 * only visible to the Frog Studios team and form the starting point of the paid proposal.
 */
@Component
public class BrandDnaEngine {

    public record Result(Map<String, Object> publicReport, Map<String, Object> studioReport, String primaryArchetype, int overallScore) {}

    private record Scored(Archetype a, double score) {}

    public Result run(BrandDnaInput in, LogoAnalysis logo) {
        Industry industry = DnaCatalog.industry(in.industry());
        List<Scored> ranked = rankArchetypes(in, logo, industry);
        Scored primary = ranked.get(0), secondary = ranked.get(1);

        List<Map<String, Object>> strands = strands(in, logo, industry, primary.a());
        int overall = (int) Math.round(strands.stream().mapToDouble(s -> ((Number) s.get("score")).doubleValue() * ((Number) s.get("weight")).doubleValue()).sum()
                / strands.stream().mapToDouble(s -> ((Number) s.get("weight")).doubleValue()).sum());

        Map<String, Object> pub = new LinkedHashMap<>();
        pub.put("company", in.companyName());
        pub.put("industry", industry.name());
        pub.put("overall", overall(overall, primary.a(), in));
        pub.put("archetype", archetypeBlock(primary, secondary));
        pub.put("personality", personality(in));
        pub.put("voice", voice(primary.a(), secondary.a(), in));
        pub.put("strands", strands.stream().map(s -> { Map<String, Object> m = new LinkedHashMap<>(s); m.remove("weight"); return m; }).toList());
        pub.put("logo", logoBlock(logo, primary.a(), industry, in));
        pub.put("alignment", alignment(in, logo, primary.a(), industry));
        pub.put("quickWins", quickWins(in, logo, strands, primary.a()));
        pub.put("locked", locked(in));

        Map<String, Object> studio = studioDraft(in, logo, industry, primary.a(), secondary.a(), strands);
        return new Result(pub, studio, primary.a().key(), overall);
    }

    // ------------------------------------------------------------------ archetypes

    private List<Scored> rankArchetypes(BrandDnaInput in, LogoAnalysis logo, Industry industry) {
        int[] v = DnaCatalog.AXES.stream().mapToInt(a -> in.slider(a.key())).toArray();
        Set<String> values = new HashSet<>(in.values() == null ? List.of() : in.values());
        List<Scored> out = new ArrayList<>();
        for (Archetype a : DnaCatalog.ARCHETYPES) {
            double d = 0;
            for (int i = 0; i < v.length; i++) d += Math.pow(v[i] - a.vector()[i], 2);
            double score = 100 - Math.sqrt(d / v.length) * 1.15;
            score += 6 * values.stream().filter(a.values()::contains).count();
            if (logo != null)
                for (LogoAnalysis.Swatch s : logo.palette())
                    if (s.chromatic() || s.family().equals("black")) if (a.colors().contains(s.family())) score += 8 * s.share();
            if (industry.archetypes().contains(a.key())) score += 4;
            out.add(new Scored(a, score));
        }
        out.sort(Comparator.comparingDouble(Scored::score).reversed());
        return out;
    }

    private Map<String, Object> archetypeBlock(Scored p, Scored s) {
        double total = Math.max(1, p.score()) + Math.max(1, s.score());
        int pShare = (int) Math.round(Math.max(1, p.score()) / total * 100);
        pShare = Math.max(55, Math.min(85, pShare + 10)); // the primary should read as dominant
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("primary", archetypeView(p.a(), pShare));
        m.put("secondary", archetypeView(s.a(), 100 - pShare));
        m.put("summary", "At its core, your brand behaves like " + p.a().name() + ", with a streak of "
                + s.a().name().replace("The ", "the ") + ". " + p.a().description());
        return m;
    }

    private Map<String, Object> archetypeView(Archetype a, int share) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", a.key());
        m.put("name", a.name());
        m.put("motto", a.motto());
        m.put("description", a.description());
        m.put("traits", a.traits());
        m.put("share", share);
        m.put("seenIn", a.brandsLike());
        return m;
    }

    // ------------------------------------------------------------------ personality & voice

    private List<Map<String, Object>> personality(BrandDnaInput in) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Axis a : DnaCatalog.AXES) {
            int v = in.slider(a.key());
            String lean = v < 40 ? a.left() : v > 60 ? a.right() : "Balanced";
            String strength = Math.abs(v - 50) >= 35 ? "strongly " : Math.abs(v - 50) >= 10 ? "" : "";
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", a.key());
            m.put("left", a.left());
            m.put("right", a.right());
            m.put("value", v);
            m.put("reading", lean.equals("Balanced") ? "Balanced between " + a.left().toLowerCase() + " and " + a.right().toLowerCase()
                    : (strength.isEmpty() ? "Leans " : "Strongly ") + lean.toLowerCase());
            out.add(m);
        }
        return out;
    }

    private Map<String, Object> voice(Archetype p, Archetype s, BrandDnaInput in) {
        List<String> traits = new ArrayList<>(p.traits().subList(0, 2));
        traits.add(s.traits().get(0));
        String register = in.slider("tone") > 65 ? "Polished and precise" : in.slider("tone") < 35 ? "Conversational and light" : "Warm but considered";
        String sentence = in.slider("energy") > 65 ? "Short, punchy sentences that lead with the verb." : in.slider("energy") < 35
                ? "Unhurried sentences with room to breathe." : "A mix of short hooks and fuller explanations.";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("traits", traits);
        m.put("register", register);
        m.put("rhythm", sentence);
        m.put("weSay", p.weSay());
        m.put("weAvoid", p.weAvoid());
        m.put("sampleLine", sampleLine(p, in));
        return m;
    }

    private String sampleLine(Archetype p, BrandDnaInput in) {
        String c = in.companyName();
        String aud = shortAudience(in.audience());
        return switch (p.key()) {
            case "innocent" -> c + ". Simply good, for " + aud + ".";
            case "sage" -> "The clearest way for " + aud + " to understand what matters. That's " + c + ".";
            case "explorer" -> c + " is for " + aud + " who'd rather go further.";
            case "outlaw" -> "Enough of the same old. " + c + " does it differently.";
            case "magician" -> "Imagine what changes for " + aud + " when " + c + " is in the room.";
            case "hero" -> c + ": built for " + aud + " who refuse to settle.";
            case "lover" -> c + ". Crafted for " + aud + " who notice the details.";
            case "jester" -> "Let's be honest: " + aud + " deserve more fun. Enter " + c + ".";
            case "everyman" -> c + " is made for real people: " + aud + ", every day.";
            case "caregiver" -> "For " + aud + ", " + c + " is the support you can count on.";
            case "ruler" -> c + ". The standard " + aud + " measure everyone else by.";
            default -> c + " helps " + aud + " make something original.";
        };
    }

    private static String shortAudience(String audience) {
        if (audience == null || audience.isBlank()) return "your customers";
        String a = audience.trim().split("[.;,\\n]|\\s(?:who|that|which|looking|wanting|seeking)\\s")[0].trim();
        if (a.isEmpty()) return "your customers";
        String[] words = a.split("\\s+");
        if (words.length > 8) a = String.join(" ", Arrays.copyOf(words, 8));
        a = a.replaceAll("[,:]+$", "");
        return Character.toLowerCase(a.charAt(0)) + a.substring(1);
    }

    // ------------------------------------------------------------------ DNA strands

    private List<Map<String, Object>> strands(BrandDnaInput in, LogoAnalysis logo, Industry industry, Archetype primary) {
        List<Map<String, Object>> out = new ArrayList<>();

        // Clarity: how sharply the brand can say who it is for and why it is different.
        int desc = words(in.description()), aud = words(in.audience()), diff = words(in.differentiator());
        double clarity = 30 + band(desc, 12, 60) * 25 + band(aud, 4, 25) * 20 + band(diff, 6, 40) * 25;
        out.add(strand("clarity", "Clarity", clarity, 1.2,
                clarity >= 70 ? "You can explain who you serve and why you're different. That's rarer than it sounds."
                        : "Your story is still general. A sharper line on who you serve and why you're different would lift everything else."));

        // Distinctiveness: standing apart from the category.
        double extremity = DnaCatalog.AXES.stream().mapToDouble(a -> Math.abs(in.slider(a.key()) - 50)).average().orElse(0) / 50; // 0..1
        double dist = 40 + extremity * 30 + band(diff, 6, 40) * 15;
        String dominant = logo == null ? null : dominantChromatic(logo);
        if (logo != null) {
            if (dominant != null && industry.clicheColors().contains(dominant)) dist -= 12;
            else if (dominant != null) dist += 10;
        }
        out.add(strand("distinctiveness", "Distinctiveness", dist, 1.2,
                dominant != null && industry.clicheColors().contains(dominant)
                        ? "Your lead colour (" + dominant + ") is the one most " + industry.name().toLowerCase() + " brands reach for, so it's harder to be remembered."
                        : extremity < 0.25 ? "Your personality sits close to the middle on most axes. Brands that pick a side are easier to remember."
                        : "You've taken clear positions on personality, which helps you stand out."));

        // Coherence: does the logo look like the personality you described?
        double coherence = 60;
        String coherenceNote = "Upload a logo to check whether your visuals match your personality.";
        if (logo != null) {
            List<String> gaps = new ArrayList<>();
            double energy = in.slider("energy") / 100.0, serious = in.slider("tone") / 100.0, exclusive = in.slider("reach") / 100.0;
            double vivid = Math.min(1, logo.colorfulness() * 1.6);
            coherence = 85;
            if (energy > 0.65 && vivid < 0.25) { coherence -= 18; gaps.add("you describe a bold brand, but the logo is muted"); }
            if (energy < 0.35 && vivid > 0.6) { coherence -= 14; gaps.add("you describe a calm brand, but the logo is loud"); }
            if (serious > 0.7 && logo.palette().stream().filter(LogoAnalysis.Swatch::chromatic).count() >= 4) { coherence -= 10; gaps.add("a serious tone usually wants a tighter palette"); }
            if (exclusive > 0.7 && logo.warmth() > 0.5 && vivid > 0.55) { coherence -= 10; gaps.add("premium positioning tends to read better with deeper, quieter colour"); }
            long fit = logo.palette().stream().filter(s -> primary.colors().contains(s.family())).count();
            coherence += fit > 0 ? 8 : -6;
            coherenceNote = gaps.isEmpty() ? "Your logo and your personality are telling the same story."
                    : "Mixed signals: " + String.join("; ", gaps) + ".";
        }
        out.add(strand("coherence", "Visual–verbal coherence", coherence, 1.0, coherenceNote));

        // Emotional pull.
        long emo = in.values() == null ? 0 : in.values().stream().filter(DnaCatalog.EMOTIONAL_VALUES::contains).count();
        double emotion = 30 + in.slider("appeal") * 0.4 + emo * 8 + (logo == null ? 0 : Math.max(0, logo.warmth()) * 10);
        out.add(strand("emotion", "Emotional pull", emotion, 0.9,
                emotion >= 65 ? "There's real feeling in this brand. Make sure the content earns it with stories, not adjectives."
                        : "Right now the brand leans on logic. One human story per month would add the pull that features can't."));

        // Credibility.
        int stageIdx = Math.max(0, idx(DnaCatalog.STAGES, in.stage()));
        double cred = 35 + stageIdx * 7 + in.slider("stance") * 0.15 + (notBlank(in.website()) ? 10 : 0)
                + (logo != null && logo.contrastRatio() >= 4.5 ? 10 : logo != null ? -5 : 0);
        out.add(strand("credibility", "Credibility", cred, 1.0,
                logo != null && logo.contrastRatio() < 3 ? "Your logo colours are low-contrast, which hurts legibility on small screens and signs."
                        : !notBlank(in.website()) ? "Without a website to back it up, trust has to be earned elsewhere. Proof and testimonials matter more."
                        : "The basics of trust are in place. Proof (results, names, numbers) is the next lever."));

        // Modernity.
        double modern = 25 + in.slider("tradition") * 0.5 + (logo == null ? 5 : switch (logo.complexity()) {
            case "minimal" -> 18; case "balanced" -> 10; default -> -4; });
        out.add(strand("modernity", "Modernity", modern, 0.7,
                modern >= 65 ? "You read as current. Keep the system flexible so it stays that way."
                        : in.slider("tradition") < 35 ? "You've chosen heritage over trend. That's a strength if you own it on purpose."
                        : "There's room to feel more current. Simplifying the mark and type often does most of the work."));
        return out;
    }

    private Map<String, Object> strand(String key, String name, double score, double weight, String insight) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("name", name);
        m.put("score", (int) Math.round(Math.max(5, Math.min(98, score))));
        m.put("weight", weight);
        m.put("insight", insight);
        return m;
    }

    private Map<String, Object> overall(int score, Archetype primary, BrandDnaInput in) {
        String tier = score >= 80 ? "Distinct DNA" : score >= 65 ? "Strong foundation" : score >= 50 ? "Emerging identity" : "Undefined identity";
        String summary = switch (tier) {
            case "Distinct DNA" -> in.companyName() + " already has a clear, ownable identity. The work now is scaling it consistently across every channel.";
            case "Strong foundation" -> in.companyName() + " has a solid core. A few sharper decisions would turn it into something people instantly recognise.";
            case "Emerging identity" -> in.companyName() + " has the raw material of a strong brand, but it isn't yet saying one clear thing.";
            default -> in.companyName() + " is still being described rather than defined. That's the best time to build it properly.";
        };
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("score", score);
        m.put("tier", tier);
        m.put("summary", summary);
        m.put("note", "Indicative score based on your answers and logo. The full audit adds market, competitor and audience research.");
        return m;
    }

    // ------------------------------------------------------------------ logo

    private Map<String, Object> logoBlock(LogoAnalysis logo, Archetype primary, Industry industry, BrandDnaInput in) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (logo == null) { m.put("provided", false); return m; }
        m.put("provided", true);
        List<Map<String, Object>> palette = new ArrayList<>();
        for (LogoAnalysis.Swatch s : logo.palette()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("hex", s.hex());
            p.put("share", (int) Math.round(s.share() * 100));
            p.put("family", s.family());
            p.put("meaning", DnaCatalog.COLOR_MEANING.getOrDefault(s.family(), ""));
            palette.add(p);
        }
        m.put("palette", palette);
        m.put("temperature", logo.warmth() > 0.25 ? "Warm" : logo.warmth() < -0.25 ? "Cool" : "Neutral");
        m.put("vibrancy", logo.colorfulness() > 0.45 ? "Vivid" : logo.colorfulness() > 0.2 ? "Moderate" : "Muted");
        m.put("contrast", logo.contrastRatio());
        m.put("contrastRating", logo.contrastRatio() >= 7 ? "Excellent" : logo.contrastRatio() >= 4.5 ? "Good" : logo.contrastRatio() >= 3 ? "Borderline" : "Low");
        m.put("complexity", logo.complexity());
        m.put("shape", logo.shape());

        List<String> readouts = new ArrayList<>();
        String dom = dominantChromatic(logo);
        if (dom != null) readouts.add("Your lead colour is " + dom + ", which people read as " + DnaCatalog.COLOR_MEANING.get(dom) + ".");
        else readouts.add("Your mark is monochrome. That's confident and versatile, but you'll need an accent colour to own a space.");
        if (dom != null && industry.clicheColors().contains(dom))
            readouts.add(cap(dom) + " is very common in " + industry.name().toLowerCase() + ". Distinctive secondary colours and typography will do more of the work.");
        if (logo.contrastRatio() < 3) readouts.add("Contrast between your colours is low (" + logo.contrastRatio() + ":1). The mark may disappear on small screens or busy photos.");
        if ("detailed".equals(logo.complexity())) readouts.add("The mark is detailed. Check that it survives at 32 px (favicons, profile pictures).");
        if (logo.shape().contains("wordmark")) readouts.add("It's a wide wordmark. You'll want a compact symbol version for social avatars.");
        m.put("readouts", readouts);
        return m;
    }

    private static String dominantChromatic(LogoAnalysis logo) {
        return logo.palette().stream().filter(LogoAnalysis.Swatch::chromatic).findFirst().map(LogoAnalysis.Swatch::family).orElse(null);
    }

    // ------------------------------------------------------------------ alignment & quick wins

    private List<Map<String, Object>> alignment(BrandDnaInput in, LogoAnalysis logo, Archetype primary, Industry industry) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> values = new HashSet<>(in.values() == null ? List.of() : in.values());
        long valueFit = values.stream().filter(primary.values()::contains).count();
        out.add(check("Values match your archetype", valueFit >= 1,
                valueFit >= 1 ? "Your values support how the brand behaves." : "Your values point one way and your personality another. Pick which one leads."));
        if (logo != null) {
            boolean colorFit = logo.palette().stream().anyMatch(s -> primary.colors().contains(s.family()));
            out.add(check("Colour supports your archetype", colorFit,
                    colorFit ? "Your palette carries the right emotional signals." : primary.name() + " brands usually lean on " + String.join(", ", primary.colors()) + "."));
            out.add(check("Legible at small sizes", logo.contrastRatio() >= 3, "Contrast ratio " + logo.contrastRatio() + ":1"));
        }
        out.add(check("Audience is defined", words(in.audience()) >= 4,
                words(in.audience()) >= 4 ? "You know who you're talking to." : "\"Everyone\" is not an audience. Name the first customer you want."));
        out.add(check("Differentiator is stated", words(in.differentiator()) >= 6,
                words(in.differentiator()) >= 6 ? "You can say why you, not them." : "Without a stated difference, people compare you on price."));
        return out;
    }

    private Map<String, Object> check(String label, boolean ok, String detail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("ok", ok);
        m.put("detail", detail);
        return m;
    }

    private List<String> quickWins(BrandDnaInput in, LogoAnalysis logo, List<Map<String, Object>> strands, Archetype primary) {
        List<Map<String, Object>> sorted = new ArrayList<>(strands);
        sorted.sort(Comparator.comparingInt(s -> ((Number) s.get("score")).intValue()));
        List<String> wins = new ArrayList<>();
        for (Map<String, Object> s : sorted) {
            String w = switch ((String) s.get("key")) {
                case "clarity" -> "Write one sentence: \"We help [specific audience] [achieve outcome] by [your difference].\" Put it at the top of your website and in every bio.";
                case "distinctiveness" -> "Choose one signature element (a colour, a phrase or a visual device) and use it in every post for 30 days.";
                case "coherence" -> "Line up your last 9 posts next to your logo. Anything that doesn't feel like the same brand goes into a 'don't' list.";
                case "emotion" -> "Replace one product post a week with a customer or team story told in their own words.";
                case "credibility" -> (notBlank(in.website()) ? "Add three proof points (a number, a client name, a testimonial) above the fold on your homepage."
                        : "Pin three proof points (a number, a client name, a testimonial) to the top of your main social profile, then give them a home on a simple website.");
                default -> "Simplify your logo for small sizes: test it as a 32 px avatar and remove anything that blurs.";
            };
            wins.add(w);
            if (wins.size() == 2) break;
        }
        wins.add("Write in the " + primary.name().replace("The ", "") + " voice: use words like \"" + String.join("\", \"", primary.weSay().subList(0, 2))
                + "\" and drop " + primary.weAvoid().get(0) + ".");
        return wins;
    }

    // ------------------------------------------------------------------ locked (paid) sections

    private List<Map<String, Object>> locked(BrandDnaInput in) {
        int offerings = Math.max(0, idx(DnaCatalog.PORTFOLIO, in.portfolio()));
        String portfolioHook = offerings == 0 ? "how " + in.companyName() + " should grow from one offering into a family"
                : "how " + in.companyName() + "'s " + in.portfolio().toLowerCase() + " should be named, nested and related";
        return List.of(
                lockedItem("architecture", "Brand Architecture", "A recommended model for " + portfolioHook + ", with a naming system and hierarchy map."),
                lockedItem("positioning", "Positioning & Messaging Framework", "Your positioning statement, value proposition and three messaging pillars, written and tested."),
                lockedItem("competitors", "Competitor Perception Map", "Where you sit against " + (notBlank(in.competitors()) ? "the competitors you named" : "your top competitors") + " on the axes buyers actually use to choose."),
                lockedItem("identity", "Visual Identity System", "Extended palette, typography, logo usage rules and a component kit built for your archetype."),
                lockedItem("content", "Content & Channel Strategy", "Content pillars, formats and a channel mix for your goal: " + (notBlank(in.goal()) ? in.goal().toLowerCase() : "growth") + "."),
                lockedItem("roadmap", "90-Day Brand Roadmap", "A week-by-week plan with owners, budgets and the metrics we'd track on your Frog Studios dashboard."));
    }

    private Map<String, Object> lockedItem(String key, String title, String teaser) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("title", title);
        m.put("teaser", teaser);
        return m;
    }

    // ------------------------------------------------------------------ studio-only draft

    private Map<String, Object> studioDraft(BrandDnaInput in, LogoAnalysis logo, Industry industry, Archetype p, Archetype s, List<Map<String, Object>> strands) {
        Map<String, Object> m = new LinkedHashMap<>();
        int offerings = Math.max(0, idx(DnaCatalog.PORTFOLIO, in.portfolio()));
        String model;
        String rationale;
        if (offerings <= 1) {
            model = "Branded house";
            rationale = "With a small portfolio, every offering should borrow equity from the master brand. Use descriptive sub-names (\"" + in.companyName() + " Studio\", \"" + in.companyName() + " Pro\").";
        } else if (in.separateAudiences() && offerings >= 3) {
            model = "House of brands";
            rationale = "Many offerings serving different audiences. Give each one its own identity so a mismatch in one does not dilute the others, with " + in.companyName() + " as a corporate endorser for investors and talent.";
        } else if (in.separateAudiences()) {
            model = "Endorsed brands";
            rationale = "Offerings speak to different audiences but benefit from the parent's credibility. Use distinct names with a consistent \"by " + in.companyName() + "\" endorsement.";
        } else {
            model = "Hybrid (branded house with sub-brands)";
            rationale = "A growing portfolio for one audience. Keep the master brand dominant, and promote only hero products to named sub-brands with their own accent colour.";
        }
        m.put("architecture", Map.of("model", model, "rationale", rationale));

        String aud = notBlank(in.audience()) ? lowerFirst(in.audience().trim().replaceAll("\\.$", "")) : "[define primary audience]";
        String diff = notBlank(in.differentiator()) ? in.differentiator().trim() : "[define differentiator]";
        m.put("positioningDraft", "For " + aud + ", " + in.companyName() + " is the " + industry.name().toLowerCase()
                + " brand that " + diff.replaceAll("\\.$", "") + ", because we bring " + String.join(", ", p.traits()).toLowerCase() + " to every interaction.");

        List<String> values = in.values() == null || in.values().isEmpty() ? new ArrayList<>(p.values()) : in.values();
        m.put("messagingPillars", values.stream().limit(3).map(v -> v + ": what " + in.companyName() + " proves about " + v.toLowerCase() + ", and the evidence behind it").toList());
        m.put("contentPillars", contentPillars(p));
        m.put("channels", industry.channels());
        if (logo != null && !logo.palette().isEmpty()) {
            String lead = logo.palette().stream().filter(LogoAnalysis.Swatch::chromatic).map(LogoAnalysis.Swatch::hex).findFirst().orElse("#ff9000");
            m.put("paletteSuggestions", Map.of(
                    "complementaryAccent", ColorMath.rotate(lead, 180, 0.1),
                    "analogousSupport", ColorMath.rotate(lead, 30, 0),
                    "deepNeutral", "#111111"));
        }
        m.put("weakestStrands", strands.stream().sorted(Comparator.comparingInt(x -> ((Number) x.get("score")).intValue()))
                .limit(2).map(x -> x.get("name")).collect(Collectors.toList()));
        m.put("archetypes", List.of(p.name(), s.name()));
        m.put("competitorsNamed", notBlank(in.competitors()) ? in.competitors().trim() : "none provided");
        m.put("recommendedServices", recommendedServices(in, strands));
        m.put("roadmap", List.of(
                "Weeks 1–2: discovery workshop, stakeholder interviews, competitor audit",
                "Weeks 3–4: positioning, messaging framework, architecture decision",
                "Weeks 5–8: identity system, templates, website and social refresh",
                "Weeks 9–12: launch content sprint, dashboard tracking, first optimisation review"));
        return m;
    }

    private List<String> contentPillars(Archetype p) {
        return switch (p.key()) {
            case "sage" -> List.of("Explainers and myth-busting", "Data-backed insights", "Expert interviews");
            case "hero" -> List.of("Customer wins and results", "Behind-the-scenes grit", "Challenges and calls to action");
            case "caregiver" -> List.of("Helpful how-tos", "Community and customer care stories", "Reassurance and FAQs");
            case "jester" -> List.of("Memes and trend-jacking", "Relatable everyday moments", "Playful product demos");
            case "ruler" -> List.of("Signature craftsmanship", "Leadership perspective", "Exclusive previews");
            case "lover" -> List.of("Sensory close-ups", "Rituals and experiences", "Collaborations");
            case "outlaw" -> List.of("Category call-outs", "Manifesto content", "Unfiltered founder takes");
            case "explorer" -> List.of("Journeys and field stories", "Discovery guides", "User adventures");
            case "magician" -> List.of("Before/after transformations", "Visionary product reveals", "Future-of-the-category takes");
            case "innocent" -> List.of("Simple daily rituals", "Origins and ingredients", "Feel-good community moments");
            case "everyman" -> List.of("Real customer voices", "Practical tips", "Local and community moments");
            default -> List.of("Process and making-of", "Showcases", "Tools and templates");
        };
    }

    private List<String> recommendedServices(BrandDnaInput in, List<Map<String, Object>> strands) {
        List<String> out = new ArrayList<>();
        out.add("Brand strategy & positioning");
        int coherence = strands.stream().filter(s -> s.get("key").equals("coherence")).mapToInt(s -> ((Number) s.get("score")).intValue()).findFirst().orElse(60);
        int modern = strands.stream().filter(s -> s.get("key").equals("modernity")).mapToInt(s -> ((Number) s.get("score")).intValue()).findFirst().orElse(60);
        if (coherence < 70 || modern < 55 || "Rebrand or refresh".equals(in.goal()) || "Launch a new brand".equals(in.goal())) out.add("Visual identity design");
        if (!notBlank(in.website())) out.add("Website design & build");
        out.add("Content production (video & social)");
        out.add("Performance tracking with a dedicated analyst");
        return out;
    }

    // ------------------------------------------------------------------ utils

    private static int idx(List<String> list, String v) { return v == null ? -1 : list.indexOf(v); }
    private static int words(String s) { return s == null || s.isBlank() ? 0 : s.trim().split("\\s+").length; }
    private static double band(int n, int lo, int hi) { return n <= 0 ? 0 : n >= lo ? (n > hi * 2 ? 0.7 : 1) : (double) n / lo; }
    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static String lowerFirst(String s) { return s.length() > 1 && Character.isUpperCase(s.charAt(0)) && !Character.isUpperCase(s.charAt(1)) ? Character.toLowerCase(s.charAt(0)) + s.substring(1) : s; }
    private static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
