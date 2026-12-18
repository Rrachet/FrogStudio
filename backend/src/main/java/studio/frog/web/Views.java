package studio.frog.web;

import java.util.LinkedHashMap;
import java.util.Map;
import studio.frog.domain.AppUser;

final class Views {
    private Views() {}

    static Map<String, Object> user(AppUser u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("email", u.getEmail());
        m.put("name", u.getFullName());
        m.put("role", u.getRole().name());
        m.put("company", u.getCompanyName());
        m.put("industry", u.getIndustry());
        m.put("website", u.getWebsite());
        m.put("active", u.isActive());
        m.put("analyst", u.getAnalyst() == null ? null : Map.of("id", u.getAnalyst().getId(), "name", u.getAnalyst().getFullName(), "email", u.getAnalyst().getEmail()));
        m.put("createdAt", u.getCreatedAt().toString());
        m.put("lastLoginAt", u.getLastLoginAt() == null ? null : u.getLastLoginAt().toString());
        return m;
    }

    static String clean(String s, int max) {
        if (s == null) return null;
        String t = s.strip().replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "");
        if (t.isEmpty()) return null;
        return t.length() > max ? t.substring(0, max) : t;
    }

    static boolean isEmail(String s) {
        return s != null && s.length() <= 254 && s.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    }
}
