package com.example.sowetomarketplace.data.insights;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Deterministic calculations over real listings and completed purchases. No inferred quality or accuracy. */
public final class MarketInsightsEngine {
    public static final long DAY_MS = 86400000L;
    public static final int WINDOW_DAYS = 7;
    private MarketInsightsEngine() {}
    public enum Freshness { RECENT, STALE, UNKNOWN }
    public enum Fulfilment { ANY, PICKUP, DELIVERY }

    public static final class Listing {
        public final String id, title, category, sellerName, vendorId, unit, currency, status, imageUrl;
        public final long unitPriceMinor, updatedAt;
        public final int stock;
        public final boolean draft, pickup, delivery;
        public Listing(String id, String title, String category, String sellerName, String vendorId, String unit,
                       String currency, long unitPriceMinor, int stock, String status, boolean draft, long updatedAt) {
            this(id, title, category, sellerName, vendorId, unit, currency, unitPriceMinor,
                    stock, status, draft, updatedAt, "", true, true);
        }
        public Listing(String id, String title, String category, String sellerName, String vendorId, String unit,
                       String currency, long unitPriceMinor, int stock, String status, boolean draft, long updatedAt,
                       String imageUrl, boolean pickup, boolean delivery) {
            this.imageUrl = safe(imageUrl); this.pickup = pickup; this.delivery = delivery;
            this.id = id; this.title = safe(title); this.category = safe(category); this.sellerName = safe(sellerName);
            this.vendorId = safe(vendorId); this.unit = normalizeUnit(unit); this.currency = safe(currency).toUpperCase(Locale.ROOT);
            this.unitPriceMinor = unitPriceMinor; this.stock = stock; this.status = safe(status); this.draft = draft; this.updatedAt = updatedAt;
        }
        public boolean active() { return !draft && stock > 0 && unitPriceMinor > 0 && ("LIVE".equals(status) || "LOW_STOCK".equals(status)); }
    }
    public static final class Request {
        public final List<String> keywords;
        public final String category, unit, currency;
        public final BigDecimal quantity;
        public final Long budgetMinor, minimumMinor, maximumTotalMinor;
        public final boolean perUnitBudget;
        public final Fulfilment fulfilment;
        public Request(List<String> keywords, String category, String unit, BigDecimal quantity, Long budgetMinor, boolean perUnitBudget, String currency) {
            this(keywords, category, unit, quantity, null, budgetMinor, perUnitBudget, currency);
        }
        public Request(List<String> keywords, String category, String unit, BigDecimal quantity, Long minimumMinor, Long budgetMinor, boolean perUnitBudget, String currency) {
            this(keywords, category, unit, quantity, minimumMinor, budgetMinor, perUnitBudget, currency, null);
        }
        public Request(List<String> keywords, String category, String unit, BigDecimal quantity, Long minimumMinor, Long budgetMinor, boolean perUnitBudget, String currency, Long maximumTotalMinor) {
            this(keywords, category, unit, quantity, minimumMinor, budgetMinor, perUnitBudget, currency, maximumTotalMinor, Fulfilment.ANY);
        }
        public Request(List<String> keywords, String category, String unit, BigDecimal quantity, Long minimumMinor,
                       Long budgetMinor, boolean perUnitBudget, String currency, Long maximumTotalMinor, Fulfilment fulfilment) {
            this.fulfilment = fulfilment;
            this.keywords = keywords == null ? Collections.emptyList() : new ArrayList<>(keywords);
            this.category = safe(category); this.unit = unit == null ? "" : normalizeUnit(unit);
            this.quantity = quantity == null ? BigDecimal.ONE : quantity;
            this.minimumMinor = minimumMinor; this.budgetMinor = budgetMinor; this.perUnitBudget = perUnitBudget;
            this.maximumTotalMinor = maximumTotalMinor;
            this.currency = currency == null ? "ZMW" : currency.toUpperCase(Locale.ROOT);
        }
    }
    public static final class Offer {
        public final Listing listing;
        public final BigDecimal quantity;
        public final long totalMinor;
        public final Freshness freshness;
        private Offer(Listing listing, BigDecimal quantity, long totalMinor, long now) {
            this.listing = listing; this.quantity = quantity; this.totalMinor = totalMinor;
            freshness = listing.updatedAt <= 0 || listing.updatedAt > now ? Freshness.UNKNOWN
                    : now - listing.updatedAt <= WINDOW_DAYS * DAY_MS ? Freshness.RECENT : Freshness.STALE;
        }
    }
    public static final class PriceGroup {
        public final String title, category, unit, currency;
        public final List<Offer> offers;
        public final int freshSampleCount;
        public final Long minUnitPriceMinor, maxUnitPriceMinor;
        private PriceGroup(List<Offer> values) {
            Offer first = values.get(0); title = first.listing.title; category = first.listing.category;
            unit = first.listing.unit; currency = first.listing.currency; offers = Collections.unmodifiableList(values);
            int count = 0; Long min = null, max = null;
            for (Offer offer : values) if (offer.freshness == Freshness.RECENT) {
                count++; long value = offer.listing.unitPriceMinor;
                min = min == null ? value : Math.min(min, value); max = max == null ? value : Math.max(max, value);
            }
            freshSampleCount = count; minUnitPriceMinor = min; maxUnitPriceMinor = max;
        }
        public boolean hasComparableHistory() { return freshSampleCount >= 2; }
    }
    public static final class Comparison {
        public final List<Offer> offers;
        public final List<PriceGroup> groups;
        public final String message;
        public final Offer closestOverBudget;
        private Comparison(List<Offer> offers, List<PriceGroup> groups, String message, Offer closestOverBudget) {
            this.closestOverBudget = closestOverBudget;
            this.offers = Collections.unmodifiableList(offers); this.groups = Collections.unmodifiableList(groups); this.message = message;
        }
    }
    public static Comparison compare(List<Listing> listings, Request request, long now) {
        List<Offer> offers = new ArrayList<>();
        if (request.quantity.signum() <= 0) return new Comparison(offers, Collections.emptyList(), "Enter a quantity greater than zero.", null);
        Offer closest = null;
        String[] alternatives = normalize(String.join(" ", request.keywords)).split("\\bor\\b", -1);
        for (Listing listing : listings) {
            if (!listing.active() || !listing.currency.equals(request.currency)) continue;
            if (!request.category.isEmpty() && !normalize(listing.category).equals(normalize(request.category))) continue;
            if (!request.unit.isEmpty() && !listing.unit.equals(request.unit)) continue;
            if (request.quantity.compareTo(BigDecimal.valueOf(listing.stock)) > 0) continue;
            if (request.fulfilment == Fulfilment.PICKUP && !listing.pickup
                    || request.fulfilment == Fulfilment.DELIVERY && !listing.delivery) continue;
            if (!matchesKeywords(listing, alternatives)) continue;
            long total;
            try { total = BigDecimal.valueOf(listing.unitPriceMinor).multiply(request.quantity).setScale(0, RoundingMode.HALF_UP).longValueExact(); }
            catch (ArithmeticException tooLarge) { continue; }
            long comparisonPrice = request.perUnitBudget ? listing.unitPriceMinor : total;
            if (request.minimumMinor != null && comparisonPrice < request.minimumMinor) continue;
            Offer offer = new Offer(listing, request.quantity, total, now);
            if (request.budgetMinor != null && comparisonPrice > request.budgetMinor
                    || request.maximumTotalMinor != null && total > request.maximumTotalMinor) {
                if (closest == null || total < closest.totalMinor
                        || total == closest.totalMinor && listing.id.compareTo(closest.listing.id) < 0) closest = offer;
                continue;
            }
            offers.add(offer);
        }
        offers.sort(Comparator.comparingLong((Offer o) -> o.totalMinor).thenComparing(o -> o.listing.id));
        Map<String, List<Offer>> grouped = new LinkedHashMap<>();
        for (Offer offer : offers) {
            Listing p = offer.listing;
            String key = normalize(p.title) + "|" + normalize(p.category) + "|" + p.unit + "|" + p.currency;
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(offer);
        }
        List<PriceGroup> groups = new ArrayList<>();
        for (List<Offer> values : grouped.values()) groups.add(new PriceGroup(values));
        return new Comparison(offers, groups, offers.isEmpty()
                ? "No active offers match that product, unit, quantity and budget. Try fewer keywords, another category, or ask a seller about the unit."
                : "Comparison of active listings using listed prices and stock.", closest);
    }

    private static boolean matchesKeywords(Listing listing, String[] alternatives) {
        if (alternatives.length == 1 && alternatives[0].isBlank()) return true;
        Set<String> searchable = new HashSet<>();
        for (String word : normalize(listing.title + " " + listing.sellerName + " " + listing.category).split(" ")) {
            searchable.add(wordRoot(word));
        }
        for (String alternative : alternatives) {
            if (alternative.isBlank()) continue;
            boolean match = true;
            for (String keyword : alternative.trim().split(" ")) {
                if (!searchable.contains(wordRoot(keyword))) {
                    match = false;
                    break;
                }
            }
            if (match) return true;
        }
        return false;
    }

    private static String wordRoot(String word) {
        if (word.endsWith("oes") || word.endsWith("xes")) return word.substring(0, word.length() - 2);
        return word.length() > 3 && word.endsWith("s") && !word.endsWith("ss")
                ? word.substring(0, word.length() - 1) : word;
    }

    public static final class Sale {
        public final String productId, title, status;
        public final int quantity;
        public final long unitPriceMinor, orderedAt;
        public Sale(String productId, String title, int quantity, long unitPriceMinor, long orderedAt, String status) {
            this.productId = productId; this.title = safe(title); this.quantity = quantity; this.unitPriceMinor = unitPriceMinor; this.orderedAt = orderedAt; this.status = status;
        }
    }
    public static final class ProductTrend {
        public final String productId, title;
        public final long revenueMinor;
        public final int units, completedItemCount, distinctSalesDays, observedDays;
        public final boolean hasProjection;
        public final double averageDailyUnits, projectedNextSevenDays;
        public final Double stockCoverDays;
        private ProductTrend(String id, List<Sale> sales, Listing listing, long now) {
            productId = id; title = sales.get(0).title;
            Totals totals = new Totals(sales, now); revenueMinor = totals.revenue; units = totals.units;
            completedItemCount = sales.size(); distinctSalesDays = totals.days.size(); observedDays = totals.observedDays;
            hasProjection = distinctSalesDays >= 3; averageDailyUnits = hasProjection ? units / (double) observedDays : 0;
            projectedNextSevenDays = hasProjection ? averageDailyUnits * WINDOW_DAYS : 0;
            stockCoverDays = hasProjection && listing != null && listing.active() && averageDailyUnits > 0 ? listing.stock / averageDailyUnits : null;
        }
    }
    public static final class Summary {
        public final long revenueMinor, fromTime, toTime;
        public final int units, completedItemCount, distinctSalesDays, observedDays;
        public final boolean hasProjection;
        public final double averageDailyUnits, projectedNextSevenDays;
        public final List<ProductTrend> topProducts;
        private Summary(List<Sale> sales, List<ProductTrend> products, long now) {
            Totals totals = new Totals(sales, now); revenueMinor = totals.revenue; units = totals.units;
            completedItemCount = sales.size(); distinctSalesDays = totals.days.size(); observedDays = totals.observedDays;
            hasProjection = distinctSalesDays >= 3; averageDailyUnits = hasProjection ? units / (double) observedDays : 0;
            projectedNextSevenDays = hasProjection ? averageDailyUnits * WINDOW_DAYS : 0;
            fromTime = now - WINDOW_DAYS * DAY_MS; toTime = now; topProducts = Collections.unmodifiableList(products);
        }
    }
    public static Summary summarize(List<Listing> listings, List<Sale> history, long now) {
        List<Sale> completed = new ArrayList<>(); Map<String, List<Sale>> grouped = new LinkedHashMap<>();
        for (Sale sale : history) if ("COMPLETED".equals(sale.status) && sale.quantity > 0 && sale.unitPriceMinor >= 0
                && sale.orderedAt > 0 && sale.orderedAt >= now - WINDOW_DAYS * DAY_MS && sale.orderedAt <= now) {
            completed.add(sale); grouped.computeIfAbsent(sale.productId, ignored -> new ArrayList<>()).add(sale);
        }
        Map<String, Listing> current = new LinkedHashMap<>(); for (Listing listing : listings) current.put(listing.id, listing);
        List<ProductTrend> products = new ArrayList<>();
        for (Map.Entry<String, List<Sale>> entry : grouped.entrySet()) products.add(new ProductTrend(entry.getKey(), entry.getValue(), current.get(entry.getKey()), now));
        products.sort(Comparator.comparingLong((ProductTrend p) -> p.revenueMinor).reversed().thenComparing(p -> p.productId));
        return new Summary(completed, products, now);
    }
    private static final class Totals {
        long revenue; int units, observedDays; Set<Long> days = new HashSet<>();
        Totals(List<Sale> sales, long now) {
            long first = now;
            for (Sale sale : sales) { revenue += sale.unitPriceMinor * sale.quantity; units += sale.quantity; days.add(sale.orderedAt / DAY_MS); first = Math.min(first, sale.orderedAt); }
            observedDays = sales.isEmpty() ? 0 : (int) Math.min(WINDOW_DAYS, now / DAY_MS - first / DAY_MS + 1);
        }
    }
    public static String normalizeUnit(String value) {
        String unit = normalize(value);
        switch (unit) {
            case "": case "pcs": case "pc": case "pieces": case "piece": return "piece";
            case "kilograms": case "kilogram": case "kgs": return "kg";
            case "gram": case "grams": return "g";
            case "liter": case "liters": case "litre": case "litres": case "l": return "l";
            case "millilitre": case "millilitres": case "milliliter": case "milliliters": return "ml";
            case "bags": return "bag"; case "boxes": return "box"; case "bunches": return "bunch";
            default: return unit;
        }
    }
    private static String normalize(String text) { return safe(text).trim().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); }
    private static String safe(String text) { return text == null ? "" : text; }
}
