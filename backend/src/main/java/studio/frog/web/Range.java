package studio.frog.web;

final class Range {
    private Range() {}
    static int clampDays(int days) { return Math.max(7, Math.min(730, days)); }
}
