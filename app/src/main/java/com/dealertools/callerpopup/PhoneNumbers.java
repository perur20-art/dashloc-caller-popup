package com.dealertools.callerpopup;

/** Pure-Java phone number helpers (no Android classes). */
public final class PhoneNumbers {
    private PhoneNumbers() {}

    public static String digits(String s) {
        if (s == null) return "";
        return s.replaceAll("[^0-9]", "");
    }

    /** Last 10 digits of a number (or all digits if shorter). */
    public static String last10(String raw) {
        String d = digits(raw);
        return d.length() > 10 ? d.substring(d.length() - 10) : d;
    }

    /**
     * True if the incoming number matches one of the numbers in the comma / new-line
     * separated list. Compares the last 8 digits so +91, 0 and STD codes don't matter.
     */
    public static boolean matchesAny(String incoming, String list) {
        String in = digits(incoming);
        if (in.length() < 6 || list == null) return false;
        for (String token : list.split("[,;\\n]+")) {
            String d = digits(token);
            if (d.length() < 6) continue;
            int n = Math.min(8, Math.min(d.length(), in.length()));
            if (n < 6) continue;
            if (d.substring(d.length() - n).equals(in.substring(in.length() - n))) return true;
        }
        return false;
    }

    /** "9000000033" -> "90000 00033". */
    public static String pretty(String number10) {
        if (number10 != null && number10.length() == 10) {
            return number10.substring(0, 5) + " " + number10.substring(5);
        }
        return number10;
    }
}
