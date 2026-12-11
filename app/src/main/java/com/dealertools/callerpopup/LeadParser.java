package com.dealertools.callerpopup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java helpers (no Android classes) so the logic can be tested on any computer.
 *
 * Input: the visible texts on the Dashloc "Call Leads" screen with their screen position.
 * Output: the list of leads (customer number + time) from top to bottom.
 */
public final class LeadParser {
    private LeadParser() {}

    /** One piece of visible text on screen. */
    public static final class TextItem {
        public final String text;
        public final int top;
        public final int left;

        public TextItem(String text, int top, int left) {
            this.text = text;
            this.top = top;
            this.left = left;
        }
    }

    /** One call lead row. */
    public static final class Lead {
        /** 10 digit customer number. */
        public final String number;
        /** Raw time text such as "Today, 12:50 PM" (may be null). */
        public final String timeText;
        /** Minute of the day if the lead is from today, else null. */
        public final Integer minuteOfDay;
        public final int top;

        public Lead(String number, String timeText, Integer minuteOfDay, int top) {
            this.number = number;
            this.timeText = timeText;
            this.minuteOfDay = minuteOfDay;
            this.top = top;
        }

        public String key() {
            return number + "|" + (timeText == null ? "" : timeText);
        }
    }

    // Indian mobile number, with optional +91 / 91 / 0 in front. Spaces and hyphens are removed first.
    private static final Pattern PHONE = Pattern.compile("^(?:\\+?91|0)?([6-9]\\d{9})$");

    // "Today, 12:50 PM", "Today 12:50 pm", "Today, 17:20", "10 Dec, 5:30 PM"
    private static final Pattern TIME = Pattern.compile(
            "^([A-Za-z0-9 .]{3,20}?),?\\s*(\\d{1,2}):(\\d{2})(?:\\s*([AaPp])\\.?[Mm]\\.?)?$");

    static String clean(String s) {
        if (s == null) return "";
        return s.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ').trim();
    }

    /** Returns the 10 digit number if the whole text is a phone number, else null. */
    public static String asPhone(String text) {
        String t = clean(text).replaceAll("[\\s\\-()]", "");
        Matcher m = PHONE.matcher(t);
        return m.matches() ? m.group(1) : null;
    }

    /** True if the text looks like a lead time ("Today, 12:50 PM"). */
    public static boolean isTimeText(String text) {
        return TIME.matcher(clean(text)).matches();
    }

    /** Minute of the day (0..1439) if the text is a time on "Today", else null. */
    public static Integer minuteOfDayIfToday(String text) {
        Matcher m = TIME.matcher(clean(text));
        if (!m.matches()) return null;
        if (!m.group(1).trim().equalsIgnoreCase("today")) return null;
        int h = Integer.parseInt(m.group(2));
        int min = Integer.parseInt(m.group(3));
        String ap = m.group(4);
        if (min > 59) return null;
        if (ap != null) {
            if (h < 1 || h > 12) return null;
            if (h == 12) h = 0;
            if (ap.equalsIgnoreCase("p")) h += 12;
        } else if (h > 23) {
            return null;
        }
        return h * 60 + min;
    }

    /** Builds the lead list (top to bottom) from the visible texts. */
    public static List<Lead> parse(List<TextItem> items) {
        List<TextItem> sorted = new ArrayList<>(items);
        Collections.sort(sorted, new Comparator<TextItem>() {
            @Override
            public int compare(TextItem a, TextItem b) {
                if (a.top != b.top) return a.top < b.top ? -1 : 1;
                if (a.left != b.left) return a.left < b.left ? -1 : 1;
                return 0;
            }
        });

        List<TextItem> phones = new ArrayList<>();
        List<String> phoneNumbers = new ArrayList<>();
        List<TextItem> times = new ArrayList<>();
        for (TextItem it : sorted) {
            String p = asPhone(it.text);
            if (p != null) {
                int n = phones.size();
                // skip exact duplicates (text and description of the same view)
                if (n > 0 && phones.get(n - 1).top == it.top && phoneNumbers.get(n - 1).equals(p)) continue;
                phones.add(it);
                phoneNumbers.add(p);
            } else if (isTimeText(it.text)) {
                times.add(it);
            }
        }

        List<Lead> leads = new ArrayList<>();
        for (int i = 0; i < phones.size(); i++) {
            TextItem p = phones.get(i);
            int nextTop = i + 1 < phones.size() ? phones.get(i + 1).top : Integer.MAX_VALUE;
            String timeText = null;
            Integer minute = null;
            for (TextItem t : times) {
                if (t.top > p.top && t.top < nextTop) {
                    timeText = clean(t.text);
                    minute = minuteOfDayIfToday(t.text);
                    break;
                }
            }
            leads.add(new Lead(phoneNumbers.get(i), timeText, minute, p.top));
        }
        return leads;
    }

    private static int mod(int v) {
        return ((v % 1440) + 1440) % 1440;
    }

    /**
     * A lead is "fresh" if it is from today and was logged no earlier than two minutes
     * before the call started (and not later than 2 minutes after "now").
     */
    public static boolean isFresh(Lead lead, int nowMinute, int callStartMinute) {
        if (lead == null || lead.minuteOfDay == null) return false;
        int from = callStartMinute - 2;
        int leadOffset = mod(lead.minuteOfDay - from);
        int nowOffset = mod(nowMinute + 2 - from);
        return leadOffset <= nowOffset;
    }
}
