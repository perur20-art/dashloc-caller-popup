import com.dealertools.callerpopup.LeadParser;
import com.dealertools.callerpopup.LeadParser.Lead;
import com.dealertools.callerpopup.LeadParser.TextItem;
import com.dealertools.callerpopup.PhoneNumbers;

import java.util.ArrayList;
import java.util.List;

/** Plain Java checks for the parts of the app that don't need Android. Run: tests/run.sh */
public class LeadParserTest {
    static int failures = 0;
    static int checks = 0;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    static void eq(Object actual, Object expected, String what) {
        boolean ok = actual == null ? expected == null : actual.equals(expected);
        check(ok, what + " (expected " + expected + ", got " + actual + ")");
    }

    public static void main(String[] args) {
        String addr = "Sample Tyres Dealer, Sample Town - 10001212";

        // Layout copied from the Dashloc "Call Leads" screenshot (order and texts)
        List<TextItem> items = new ArrayList<>();
        items.add(new TextItem("LEADS", 150, 120));
        items.add(new TextItem("Call Leads", 330, 90));
        items.add(new TextItem("Enquiries", 330, 700));
        items.add(new TextItem("9000000011", 560, 190));
        items.add(new TextItem("WhatsApp", 560, 620));
        items.add(new TextItem(addr, 640, 160));
        items.add(new TextItem("Today, 12:50 PM", 760, 700));
        items.add(new TextItem("9000000022", 900, 190));
        items.add(new TextItem(addr, 980, 160));
        items.add(new TextItem("Today, 10:54 AM", 1100, 700));
        items.add(new TextItem("9000000033", 1240, 190));
        items.add(new TextItem(addr, 1320, 160));
        items.add(new TextItem("Today, 10:16 AM", 1440, 700));
        items.add(new TextItem("9000000044", 1580, 190));
        items.add(new TextItem(addr, 1660, 160));
        items.add(new TextItem("Yesterday, 6:40 PM", 1780, 700));

        List<Lead> leads = LeadParser.parse(items);
        eq(leads.size(), 4, "lead count");
        eq(leads.get(0).number, "9000000011", "lead 1 number");
        eq(leads.get(0).minuteOfDay, 12 * 60 + 50, "lead 1 minute");
        eq(leads.get(1).number, "9000000022", "lead 2 number");
        eq(leads.get(1).minuteOfDay, 10 * 60 + 54, "lead 2 minute");
        eq(leads.get(2).minuteOfDay, 10 * 60 + 16, "lead 3 minute");
        eq(leads.get(3).number, "9000000044", "lead 4 number");
        eq(leads.get(3).minuteOfDay, null, "lead 4 is yesterday so no minute");
        eq(leads.get(0).key(), "9000000011|Today, 12:50 PM", "lead key");

        // Input in random order still comes out top to bottom
        List<TextItem> shuffled = new ArrayList<>(items);
        java.util.Collections.reverse(shuffled);
        eq(LeadParser.parse(shuffled).get(0).number, "9000000011", "order independent");

        // Phone formats
        eq(LeadParser.asPhone("+91 90000 00033"), "9000000033", "+91 with spaces");
        eq(LeadParser.asPhone("090000-00033"), "9000000033", "leading zero and hyphen");
        eq(LeadParser.asPhone("919000000033"), "9000000033", "91 prefix");
        eq(LeadParser.asPhone("12345"), null, "too short");
        eq(LeadParser.asPhone("10001212"), null, "8 digit code is not a phone");
        eq(LeadParser.asPhone(addr), null, "address is not a phone");
        eq(LeadParser.asPhone("5845030778"), null, "does not start with 6-9");

        // Time formats
        eq(LeadParser.minuteOfDayIfToday("Today, 12:00 AM"), 0, "12:00 AM is 0");
        eq(LeadParser.minuteOfDayIfToday("Today, 12:30 PM"), 12 * 60 + 30, "12:30 PM");
        eq(LeadParser.minuteOfDayIfToday("Today, 11:59 PM"), 23 * 60 + 59, "11:59 PM");
        eq(LeadParser.minuteOfDayIfToday("Today, 12:50 PM"), 12 * 60 + 50, "narrow no-break space");
        eq(LeadParser.minuteOfDayIfToday("Today 9:05 am"), 9 * 60 + 5, "lowercase, no comma");
        eq(LeadParser.minuteOfDayIfToday("Today, 17:20"), 17 * 60 + 20, "24 hour");
        eq(LeadParser.minuteOfDayIfToday("10 Dec, 5:30 PM"), null, "other day");
        eq(LeadParser.minuteOfDayIfToday("Today, 13:75"), null, "bad minutes");
        eq(LeadParser.minuteOfDayIfToday("hello"), null, "not a time");

        // Freshness
        int callStart = 12 * 60 + 51;
        int now = 12 * 60 + 51;
        check(LeadParser.isFresh(leads.get(0), now, callStart), "12:50 lead is fresh for a 12:51 call");
        check(!LeadParser.isFresh(leads.get(1), now, callStart), "10:54 lead is stale");
        check(!LeadParser.isFresh(leads.get(3), now, callStart), "yesterday lead is stale");
        check(!LeadParser.isFresh(null, now, callStart), "null lead is stale");
        Lead justNow = new Lead("9000000001", "Today, 12:52 PM", 12 * 60 + 52, 0);
        check(LeadParser.isFresh(justNow, 12 * 60 + 52, 12 * 60 + 51), "lead logged a minute after the call started");
        Lead old = new Lead("9000000002", "Today, 12:48 PM", 12 * 60 + 48, 0);
        check(!LeadParser.isFresh(old, now, callStart), "3 minutes before the call is stale");
        Lead twoBefore = new Lead("9000000006", "Today, 12:49 PM", 12 * 60 + 49, 0);
        check(LeadParser.isFresh(twoBefore, now, callStart), "2 minutes before the call is fresh (IVR logs early)");
        // midnight wrap: call at 00:00, lead at 11:59 PM today (i.e. a day ago) must be stale-ish only if outside window
        Lead midnight = new Lead("9000000003", "Today, 12:00 AM", 0, 0);
        check(LeadParser.isFresh(midnight, 0, 0), "midnight call, midnight lead");
        Lead late = new Lead("9000000004", "Today, 11:59 PM", 23 * 60 + 59, 0);
        check(LeadParser.isFresh(late, 0, 0), "lead one minute before midnight, call at midnight (within 2 min)");
        Lead earlier = new Lead("9000000005", "Today, 11:30 PM", 23 * 60 + 30, 0);
        check(!LeadParser.isFresh(earlier, 0, 0), "lead 30 min before midnight is stale");

        // Duplicate text nodes for the same view collapse into one lead
        List<TextItem> dup = new ArrayList<>();
        dup.add(new TextItem("9000000033", 500, 100));
        dup.add(new TextItem("9000000033", 500, 100));
        dup.add(new TextItem("Today, 1:05 PM", 600, 600));
        eq(LeadParser.parse(dup).size(), 1, "duplicates collapse");
        eq(LeadParser.parse(new ArrayList<TextItem>()).size(), 0, "empty screen");

        // IVR number matching
        check(PhoneNumbers.matchesAny("+918000000000", "08000000000"), "+91 vs leading 0");
        check(PhoneNumbers.matchesAny("08000000000", "8000000000, 9999999999"), "second entry in list");
        check(PhoneNumbers.matchesAny("8000000000", "9999999999\n8000000000"), "new line separated");
        check(!PhoneNumbers.matchesAny("9000000033", "8000000000"), "different number");
        check(!PhoneNumbers.matchesAny("9000000033", ""), "empty list");
        check(!PhoneNumbers.matchesAny("12345", "12345"), "too short to trust");
        check(!PhoneNumbers.matchesAny(null, "8000000000"), "null incoming");
        eq(PhoneNumbers.last10("+91 90000 00033"), "9000000033", "last10");
        eq(PhoneNumbers.pretty("9000000033"), "90000 00033", "pretty");

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
