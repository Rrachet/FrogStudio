package studio.frog.domain;

public final class Enums {
    private Enums() {}

    public enum Platform { INSTAGRAM, YOUTUBE, LINKEDIN, FACEBOOK, X, WEBSITE, GOOGLE_ADS, OTHER }

    public enum Format { POST, REEL, VIDEO, STORY, CAROUSEL, ARTICLE, AD, CAMPAIGN, IDEA }

    public enum ContentStatus { IDEA, PLANNED, LIVE, COMPLETED, PAUSED }

    /** The analyst's call on whether a piece of content or marketing idea is paying off. */
    public enum Verdict { TESTING, WORKING, NEEDS_WORK, NOT_WORKING }

    public enum NoteKind { INSIGHT, RECOMMENDATION, REPORT, ALERT }

    public enum LeadSource { CONTACT_FORM, BRAND_DNA_UNLOCK, BRAND_DNA }

    public enum LeadStatus { NEW, CONTACTED, PROPOSAL_SENT, WON, LOST }

    public enum ReportStatus { FREE, UNLOCK_REQUESTED, UNLOCKED }
}
