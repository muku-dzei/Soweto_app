package com.example.sowetomarketplace.data.insights;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/** Small, deterministic form and help rules. Answers never depend on seller text or generated facts. */
public final class MarketGuideRules {
    private MarketGuideRules() {}
    public static MarketInsightsEngine.Request withTotalBudget(MarketInsightsEngine.Request request, String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return request;
        if (!text.matches("[0-9]+(?:\\.[0-9]{1,2})?")) throw invalidBudget();
        long minor;
        try { minor = new BigDecimal(text).movePointRight(2).longValueExact(); }
        catch (ArithmeticException tooLarge) { throw invalidBudget(); }
        if (minor <= 0) throw invalidBudget();
        return new MarketInsightsEngine.Request(request.keywords, request.category, request.unit, request.quantity,
                request.minimumMinor, request.budgetMinor, request.perUnitBudget, request.currency, minor, request.fulfilment);
    }
    private static final Pattern PICKUP = Pattern.compile("(?i)\\b(?:pickup|pick[ -]up)(?:\\s+only)?\\b");
    private static final Pattern DELIVERY = Pattern.compile("(?i)\\b(?:local\\s+)?delivery(?:\\s+only)?\\b");

    public static String productQuery(String raw) {
        return DELIVERY.matcher(PICKUP.matcher(raw).replaceAll(" ")).replaceAll(" ")
                .replaceAll("(?i)\\b(?:with|for|and|or)\\s*[,.!?]*$", "").trim();
    }

    public static MarketInsightsEngine.Request withFulfilment(MarketInsightsEngine.Request request, String raw) {
        boolean pickup = PICKUP.matcher(raw).find(), delivery = DELIVERY.matcher(raw).find();
        MarketInsightsEngine.Fulfilment method = pickup == delivery ? MarketInsightsEngine.Fulfilment.ANY
                : pickup ? MarketInsightsEngine.Fulfilment.PICKUP : MarketInsightsEngine.Fulfilment.DELIVERY;
        if (method == MarketInsightsEngine.Fulfilment.ANY) return request;
        return new MarketInsightsEngine.Request(request.keywords, request.category, request.unit, request.quantity,
                request.minimumMinor, request.budgetMinor, request.perUnitBudget, request.currency,
                request.maximumTotalMinor, method);
    }

    private static IllegalArgumentException invalidBudget() { return new IllegalArgumentException("Enter a total budget above zero in ZMW, with at most two decimal places."); }

    /** Null means an ordinary product search, rather than a recognised help topic. */
    public static String helpAnswer(String raw) {
        String text = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (word(text, "bemba|nyanja|tonga|lozi|shona|zulu|translate")) return "The current guide supports English. Please search in English or ask the seller for language assistance.";
        boolean asks = word(text, "how|what|where|can|help|faq|support|contact|privacy|admin|administrator")
                || text.matches("(?:payment|payments|collection|pickup|delivery|orders?|checkout|pay)[?!. ]*");
        if (!asks) return null;
        if (word(text, "privacy|personal|data")) return "The app uses account details, order items, seller notes and delivery addresses to operate the market. Shared-market requests send the relevant details to your configured server. Profile lets you sign out or change the market connection. Ask the market operator about its data handling; this guide does not state a separate privacy policy.";
        if (word(text, "admin|administrator|verification|verified")) return "Use the administrator entry on the role screen if you have an administrator account. Administrators manage seller verification, categories and activity records. Customer and trader registration does not grant administrator access.";
        if (word(text, "payment|payments|pay|paid|card|cash|money")) return "Checkout offers simulated payment choices. Payment is simulated in this app and no money is charged. Choose an available option while reviewing your order, then place the order to record it.";
        if (word(text, "collect|collection|pickup|pick up|delivery|deliver")) return "Open a listing to check its pickup and delivery options. Choose an available method at checkout; delivery requires an address and shows its fee before ordering. For pickup, check the seller location and notes. My orders shows Ready when the seller marks your item ready, followed by Completed when fulfilled.";
        if (word(text, "contact|support|phone|email|human")) return "Open the product listing to see the seller identity and location. This build does not publish a support contact address or provide in-app chat. Ask your market operator or seller through the contact arrangements they have shared with you.";
        if (word(text, "order|orders|checkout|buy|cart")) return "Open a product, choose a quantity, and add it to your cart. Open the cart, review items, select available pickup or delivery and a simulated payment choice, then place the order. My orders shows each item's progress as the seller updates it.";
        if (word(text, "help|faq|search|filter|compare|budget|category|guide")) return "Search by product, choose a category if needed, and optionally set a maximum total budget in ZMW. Only active offers with enough stock are shown. You can also ask how to order, pay, collect an order, or get help with privacy, administrator access or contact arrangements. The guide currently supports English.";
        return null;
    }
    private static boolean word(String text, String alternatives) { return Pattern.compile("(?:^|\\W)(?:" + alternatives + ")(?:$|\\W)").matcher(text).find(); }
}
