package studio.frog.dna;

import java.util.*;

/** Reference data for the Brand DNA engine: personality axes, archetypes, values, industries, colour meaning. */
public final class DnaCatalog {
    private DnaCatalog() {}

    public record Axis(String key, String left, String right) {}

    /** Slider axes, 0 = left pole, 100 = right pole. */
    public static final List<Axis> AXES = List.of(
            new Axis("tradition", "Classic", "Modern"),
            new Axis("tone", "Playful", "Serious"),
            new Axis("reach", "Accessible", "Exclusive"),
            new Axis("energy", "Calm", "Bold"),
            new Axis("stance", "Friendly", "Authoritative"),
            new Axis("appeal", "Rational", "Emotional"));

    public record Archetype(String key, String name, String motto, String description, int[] vector,
                            Set<String> values, Set<String> colors, List<String> traits,
                            List<String> weSay, List<String> weAvoid, String brandsLike) {}

    public static final List<Archetype> ARCHETYPES = List.of(
        new Archetype("innocent", "The Innocent", "Keep it pure, keep it honest.",
            "Optimistic and transparent. You win trust by being simple, wholesome and easy to believe.",
            new int[]{35, 30, 30, 20, 20, 65}, Set.of("Simplicity", "Trust", "Care", "Joy"),
            Set.of("white", "blue", "pink", "green"), List.of("Optimistic", "Honest", "Uncomplicated"),
            List.of("simple", "fresh", "honest", "good"), List.of("jargon", "fear-based hooks", "fine print"),
            "wholesome food, family and everyday-care brands"),
        new Archetype("sage", "The Sage", "The truth will set you free.",
            "Clear-thinking and evidence-led. People come to you to understand something properly.",
            new int[]{40, 85, 60, 30, 85, 20}, Set.of("Expertise", "Trust", "Innovation"),
            Set.of("blue", "navy", "grey", "purple"), List.of("Insightful", "Measured", "Credible"),
            List.of("here's why", "evidence", "understand", "clarity"), List.of("hype", "exaggeration", "slang"),
            "research, consulting, education and knowledge platforms"),
        new Archetype("explorer", "The Explorer", "Don't fence me in.",
            "Restless and independent. You sell discovery, freedom and the next horizon.",
            new int[]{65, 45, 40, 70, 40, 60}, Set.of("Freedom", "Courage", "Sustainability"),
            Set.of("green", "brown", "orange", "teal"), List.of("Adventurous", "Independent", "Authentic"),
            List.of("discover", "go further", "unmapped", "real"), List.of("comfort-zone language", "corporate polish"),
            "travel, outdoor, mobility and frontier-tech brands"),
        new Archetype("outlaw", "The Rebel", "Rules are made to be broken.",
            "Disruptive and unapologetic. You define yourself against the way things have always been done.",
            new int[]{85, 40, 55, 95, 60, 75}, Set.of("Courage", "Freedom", "Innovation"),
            Set.of("black", "red"), List.of("Provocative", "Fearless", "Raw"),
            List.of("enough", "no more", "break", "unfiltered"), List.of("hedging", "beige corporate tone"),
            "challenger brands that disrupt a sleepy category"),
        new Archetype("magician", "The Magician", "Make the impossible feel inevitable.",
            "Visionary and transformative. You promise a change that feels almost like magic.",
            new int[]{90, 55, 70, 65, 55, 80}, Set.of("Innovation", "Joy", "Excellence"),
            Set.of("purple", "black", "teal", "blue"), List.of("Visionary", "Transformative", "Charismatic"),
            List.of("imagine", "transform", "unlock", "moment"), List.of("feature lists without a story", "the mundane"),
            "breakthrough technology, entertainment and wellness transformation brands"),
        new Archetype("hero", "The Hero", "Where there's a will, there's a way.",
            "Driven and competitive. You prove your worth through performance and help customers win.",
            new int[]{60, 75, 45, 90, 75, 55}, Set.of("Performance", "Courage", "Excellence"),
            Set.of("red", "orange", "black", "blue", "navy"), List.of("Determined", "Confident", "Results-driven"),
            List.of("win", "built for", "push", "proven"), List.of("passive voice", "apologies", "maybe"),
            "sports, performance, logistics and mission-driven brands"),
        new Archetype("lover", "The Lover", "You're the only one.",
            "Sensory and intimate. You create desire through beauty, closeness and indulgence.",
            new int[]{45, 45, 85, 45, 35, 95}, Set.of("Luxury", "Craftsmanship", "Joy"),
            Set.of("red", "pink", "purple", "black", "brown", "gold"), List.of("Sensual", "Passionate", "Refined"),
            List.of("indulge", "crafted for you", "feel", "beautiful"), List.of("cold statistics", "bargain language"),
            "beauty, fashion, fine food and hospitality brands"),
        new Archetype("jester", "The Jester", "If I can't dance, it's not my revolution.",
            "Witty and irreverent. You earn attention by making people laugh and lowering their guard.",
            new int[]{75, 5, 15, 85, 10, 80}, Set.of("Joy", "Community", "Courage"),
            Set.of("yellow", "orange", "pink"), List.of("Witty", "Irreverent", "Spontaneous"),
            List.of("let's be honest", "plot twist", "seriously though"), List.of("stiff formality", "long disclaimers"),
            "snacks, consumer apps, entertainment and youth brands"),
        new Archetype("everyman", "The Everyperson", "Good, honest, and for everyone.",
            "Down-to-earth and inclusive. You belong to your customers and never talk down to them.",
            new int[]{45, 40, 5, 35, 15, 50}, Set.of("Community", "Trust", "Simplicity"),
            Set.of("blue", "brown", "green", "orange"), List.of("Relatable", "Practical", "Inclusive"),
            List.of("everyday", "real people", "fair", "together"), List.of("elitism", "exclusivity cues"),
            "retail, everyday services and community-first brands"),
        new Archetype("caregiver", "The Caregiver", "Love your neighbour.",
            "Protective and generous. You lead with empathy and make people feel safe and looked after.",
            new int[]{35, 55, 20, 20, 30, 80}, Set.of("Care", "Trust", "Community", "Sustainability"),
            Set.of("blue", "green", "teal", "pink"), List.of("Compassionate", "Reassuring", "Dependable"),
            List.of("we've got you", "care", "safe", "support"), List.of("aggressive selling", "shock tactics"),
            "healthcare, non-profit, education and family-service brands"),
        new Archetype("ruler", "The Ruler", "Power isn't everything. It's the only thing.",
            "Commanding and premium. You set the standard, offer control and signal status.",
            new int[]{15, 90, 95, 55, 95, 35}, Set.of("Luxury", "Excellence", "Trust", "Performance"),
            Set.of("black", "navy", "gold", "purple"), List.of("Authoritative", "Premium", "Composed"),
            List.of("the standard", "uncompromising", "legacy", "precision"), List.of("slang", "discount talk", "emoji"),
            "luxury, finance, enterprise and real-estate brands"),
        new Archetype("creator", "The Creator", "If you can imagine it, it can be done.",
            "Original and expressive. You value craft, invention and the freedom to make something new.",
            new int[]{80, 35, 55, 60, 45, 70}, Set.of("Craftsmanship", "Innovation", "Freedom"),
            Set.of("orange", "yellow", "purple", "teal"), List.of("Imaginative", "Expressive", "Inventive"),
            List.of("made", "craft", "build", "original"), List.of("templates", "me-too claims"),
            "design, creative tools, architecture and artisan brands"));

    public static final List<String> VALUES = List.of(
            "Innovation", "Trust", "Craftsmanship", "Community", "Sustainability", "Performance", "Luxury",
            "Joy", "Simplicity", "Courage", "Care", "Expertise", "Freedom", "Excellence");

    public static final Set<String> EMOTIONAL_VALUES = Set.of("Joy", "Care", "Community", "Courage", "Luxury", "Freedom");

    public record Industry(String name, Set<String> archetypes, Set<String> clicheColors, List<String> channels) {}

    public static final List<Industry> INDUSTRIES = List.of(
            new Industry("Technology & SaaS", Set.of("magician", "sage", "creator", "hero"), Set.of("blue", "purple", "navy"), List.of("LinkedIn", "YouTube", "Website & SEO", "Webinars")),
            new Industry("Healthcare & Wellness", Set.of("caregiver", "sage", "innocent"), Set.of("blue", "green", "teal"), List.of("Instagram", "YouTube", "Website & SEO", "WhatsApp")),
            new Industry("Finance & Fintech", Set.of("ruler", "sage", "hero"), Set.of("blue", "navy", "green"), List.of("LinkedIn", "YouTube", "Website & SEO", "Email")),
            new Industry("Education & EdTech", Set.of("sage", "caregiver", "explorer"), Set.of("blue", "orange", "yellow"), List.of("YouTube", "Instagram", "LinkedIn", "Webinars")),
            new Industry("Food & Beverage", Set.of("innocent", "lover", "jester", "everyman"), Set.of("red", "orange", "yellow"), List.of("Instagram", "Reels & Shorts", "Influencers", "Zomato/Swiggy listings")),
            new Industry("Fashion & Beauty", Set.of("lover", "creator", "ruler", "outlaw"), Set.of("black", "pink", "gold"), List.of("Instagram", "Reels & Shorts", "Influencers", "Pinterest")),
            new Industry("Real Estate & Infrastructure", Set.of("ruler", "caregiver", "hero"), Set.of("navy", "blue", "gold"), List.of("Instagram", "YouTube walkthroughs", "Google Ads", "WhatsApp")),
            new Industry("Hospitality & Travel", Set.of("explorer", "lover", "caregiver"), Set.of("blue", "teal", "gold"), List.of("Instagram", "YouTube", "Google Business Profile", "Influencers")),
            new Industry("Retail & E-commerce", Set.of("everyman", "jester", "lover", "creator"), Set.of("red", "orange", "blue"), List.of("Instagram", "Meta Ads", "Email & WhatsApp", "Marketplaces")),
            new Industry("Media & Entertainment", Set.of("jester", "magician", "outlaw", "creator"), Set.of("black", "red", "purple"), List.of("YouTube", "Instagram", "Reels & Shorts", "X")),
            new Industry("Non-profit & Social Impact", Set.of("caregiver", "hero", "everyman"), Set.of("green", "blue", "orange"), List.of("Instagram", "LinkedIn", "YouTube stories", "Email")),
            new Industry("Professional Services", Set.of("sage", "ruler", "hero"), Set.of("navy", "blue", "grey"), List.of("LinkedIn", "Website & SEO", "Thought-leadership articles", "Events")),
            new Industry("Manufacturing & Industrial", Set.of("hero", "ruler", "creator"), Set.of("blue", "navy", "red", "grey"), List.of("LinkedIn", "YouTube", "Trade shows", "Website & SEO")),
            new Industry("Fitness & Sports", Set.of("hero", "explorer", "outlaw"), Set.of("red", "black", "orange"), List.of("Instagram", "Reels & Shorts", "YouTube", "Community events")),
            new Industry("Automotive & Mobility", Set.of("hero", "explorer", "ruler"), Set.of("black", "red", "grey", "blue"), List.of("YouTube", "Instagram", "Google Ads", "Dealer events")),
            new Industry("Other", Set.of(), Set.of(), List.of("Instagram", "LinkedIn", "YouTube", "Website & SEO")));

    public static Industry industry(String name) {
        return INDUSTRIES.stream().filter(i -> i.name().equalsIgnoreCase(name)).findFirst().orElse(INDUSTRIES.get(INDUSTRIES.size() - 1));
    }

    public static final List<String> GOALS = List.of(
            "Launch a new brand", "Rebrand or refresh", "Grow awareness", "Generate more leads",
            "Enter a new market", "Raise funding", "Build a community");

    public static final List<String> STAGES = List.of("Idea stage", "Startup (under 2 years)", "Growing", "Established", "Enterprise");

    public static final List<String> PORTFOLIO = List.of("One product or service", "2 to 3 offerings", "4 to 10 offerings", "More than 10 offerings");

    public static final Map<String, String> COLOR_MEANING = Map.ofEntries(
            Map.entry("red", "energy, urgency and passion"),
            Map.entry("orange", "enthusiasm, warmth and creativity"),
            Map.entry("yellow", "optimism, clarity and attention"),
            Map.entry("gold", "prestige, heritage and value"),
            Map.entry("green", "growth, health and balance"),
            Map.entry("teal", "calm confidence and freshness"),
            Map.entry("blue", "trust, stability and competence"),
            Map.entry("navy", "authority, depth and reliability"),
            Map.entry("purple", "imagination, ambition and premium feel"),
            Map.entry("pink", "warmth, playfulness and care"),
            Map.entry("brown", "earthiness, craft and dependability"),
            Map.entry("black", "sophistication, power and focus"),
            Map.entry("white", "space, simplicity and honesty"),
            Map.entry("grey", "neutrality, balance and restraint"));
}
