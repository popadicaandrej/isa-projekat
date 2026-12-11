package com.onlykicks.common;

public final class Sql {

    private Sql() {
    }

    // Da korisnikov % ili _ ne bi postao dzoker znak u LIKE uslovu
    public static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static String and(String where, String condition) {
        return where.isEmpty() ? "WHERE " + condition : where + " AND " + condition;
    }

    public static long parseIdCursor(String cursor) {
        try {
            return Long.parseLong(cursor);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid cursor.");
        }
    }

    public static int clampLimit(int limit, int max) {
        return Math.max(1, Math.min(limit, max));
    }
}
