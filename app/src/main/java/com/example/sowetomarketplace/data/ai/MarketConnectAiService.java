package com.example.sowetomarketplace.data.ai;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI Service Layer for Soweto Marketplace.
 * Provides Natural Language Search Parsing (FR4), Price Advisor, Product Categorizer for "Sell" Tab,
 * and Android UI thread-safe asynchronous dispatch.
 */
public final class MarketConnectAiService {

    private static MarketConnectAiService INSTANCE;

    public static synchronized MarketConnectAiService getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new MarketConnectAiService();
        }
        return INSTANCE;
    }

    private final AIService service = new DefaultAIService();

    private static boolean containsWord(String text, String word) {
        return Pattern.compile("(?:^|\\W)" + Pattern.quote(word) + "(?:$|\\W)", Pattern.CASE_INSENSITIVE)
                .matcher(text).find();
    }

    private MarketConnectAiService() {}

    public AIService service() {
        return service;
    }

    // =========================================================================
    // 1. ENUMS & CONTRACT MODELS
    // =========================================================================

    public enum ProductCategory {
        PRODUCE("Fresh produce"),
        GROCERIES("Groceries"),
        MEAT_AND_FISH("Meat & fish"),
        CLOTHING("Clothing"),
        ELECTRONICS("Electronics"),
        HOUSEHOLD("Household"),
        HOME_DECOR("Home & Decor"),
        UNKNOWN("Unknown");

        private final String label;
        ProductCategory(String label) { this.label = label; }
        public String label() { return label; }
        public boolean isKnown() { return this != UNKNOWN; }
        public boolean isFood() { return this == PRODUCE || this == GROCERIES || this == MEAT_AND_FISH; }

        public static ProductCategory parse(String value) {
            if (value == null) return UNKNOWN;
            String v = value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('&', 'A');
            if (v.equals("FOOD")) return GROCERIES;
            for (ProductCategory category : values()) {
                if (category.label.equalsIgnoreCase(value.trim())) return category;
            }
            if (v.contains("FASHION") || v.contains("CLOTHING")) return CLOTHING;
            if (v.contains("HOME") || v.contains("DECOR")) return HOME_DECOR;
            for (ProductCategory c : values()) {
                if (c.name().equals(v)) return c;
            }
            return UNKNOWN;
        }
    }

    public enum Unit {
        KG("kg"), G("g"), LITRE("L"), ML("ml"), PIECE("pcs"), DOZEN("dozen"),
        BAG("bag"), BOX("box"), BUNCH("bunch"), HEAP("heap"), TIN("tin"), BUCKET("bucket");

        private final String label;
        Unit(String label) { this.label = label; }
        public String label() { return label; }

        public static Optional<Unit> parse(String value) {
            if (value == null) return Optional.empty();
            String v = value.trim().toLowerCase(Locale.ROOT);
            if (v.matches("kilograms?|kgs")) return Optional.of(KG);
            if (v.matches("grams?")) return Optional.of(G);
            if (v.matches("litres?|liters?")) return Optional.of(LITRE);
            if (v.matches("millilitres?|milliliters?")) return Optional.of(ML);
            if (v.matches("pieces?|pcs?|units?")) return Optional.of(PIECE);
            if (v.equals("boxes")) return Optional.of(BOX);
            if (v.equals("bunches")) return Optional.of(BUNCH);
            if (v.endsWith("s")) v = v.substring(0, v.length() - 1);
            for (Unit u : values()) {
                if (u.name().toLowerCase(Locale.ROOT).equals(v) || u.label.toLowerCase(Locale.ROOT).equals(v)) {
                    return Optional.of(u);
                }
            }
            return Optional.empty();
        }
    }

    public enum PriceBasis { UNSPECIFIED, TOTAL, PER_UNIT }
    public enum SortOrder { RELEVANCE, PRICE_ASC, PRICE_DESC, NEWEST }
    public enum Confidence { HIGH, MEDIUM, LOW }

    public enum ErrorCode {
        INVALID_INPUT, UNSUPPORTED, UNAUTHORIZED, RATE_LIMITED,
        TIMEOUT, PROVIDER_UNAVAILABLE, CIRCUIT_OPEN, MALFORMED_RESPONSE, INTERNAL
    }

    // =========================================================================
    // 2. DATA RECORDS & RESPONSE ENVELOPES
    // =========================================================================

    public static final class Clarification {
        public final String field;
        public final String question;

        public Clarification(String field, String question) {
            this.field = field;
            this.question = question;
        }
    }

    public static final class SearchQuery {
        public final String originalText;
        public final List<String> keywords;
        public final ProductCategory category;
        public final BigDecimal minPrice;
        public final BigDecimal maxPrice;
        public final PriceBasis priceBasis;
        public final String currency;
        public final BigDecimal quantity;
        public final Unit unit;
        public final String location;
        public final SortOrder sort;
        public final List<Clarification> clarifications;

        public SearchQuery(String originalText, List<String> keywords, ProductCategory category,
                           BigDecimal minPrice, BigDecimal maxPrice, PriceBasis priceBasis,
                           String currency, BigDecimal quantity, Unit unit, String location,
                           SortOrder sort, List<Clarification> clarifications) {
            this.originalText = originalText != null ? originalText : "";
            this.keywords = keywords != null ? Collections.unmodifiableList(new ArrayList<>(keywords)) : Collections.emptyList();
            this.category = category != null ? category : ProductCategory.UNKNOWN;
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
            this.priceBasis = priceBasis != null ? priceBasis : PriceBasis.UNSPECIFIED;
            this.currency = (currency == null || currency.trim().isEmpty()) ? "ZMW" : currency;
            this.quantity = quantity;
            this.unit = unit;
            this.location = location;
            this.sort = sort != null ? sort : SortOrder.RELEVANCE;
            this.clarifications = clarifications != null ? Collections.unmodifiableList(new ArrayList<>(clarifications)) : Collections.emptyList();
        }

        public boolean needsClarification() { return !clarifications.isEmpty(); }
        public String keywordText() { return String.join(" ", keywords); }
    }

    public static final class PriceAdviceRequest {
        public final String productName;
        public final ProductCategory category;
        public final Unit unit;
        public final BigDecimal proposedPrice;
        public final String location;

        public PriceAdviceRequest(String productName, ProductCategory category, Unit unit, BigDecimal proposedPrice, String location) {
            this.productName = productName;
            this.category = category;
            this.unit = unit;
            this.proposedPrice = proposedPrice;
            this.location = location;
        }
    }

    public static final class PriceAdvice {
        public final BigDecimal lowPrice;
        public final BigDecimal suggestedPrice;
        public final BigDecimal highPrice;
        public final String currency;
        public final String reasoning;
        public final float confidenceScore;

        public PriceAdvice(BigDecimal lowPrice, BigDecimal suggestedPrice, BigDecimal highPrice,
                           String currency, String reasoning, float confidenceScore) {
            this.lowPrice = lowPrice;
            this.suggestedPrice = suggestedPrice;
            this.highPrice = highPrice;
            this.currency = currency != null ? currency : "ZMW";
            this.reasoning = reasoning != null ? reasoning : "";
            this.confidenceScore = confidenceScore;
        }
    }

    public static final class ProductDraft {
        public final String title;
        public final String description;
        public final String imageUrl;

        public ProductDraft(String title, String description, String imageUrl) {
            this.title = title;
            this.description = description;
            this.imageUrl = imageUrl;
        }
    }

    public static final class ProductCategorisation {
        public final ProductCategory category;
        public final Unit suggestedUnit;
        public final String polishedTitle;
        public final String polishedDescription;
        public final List<String> suggestedTags;
        public final float confidenceScore;

        public ProductCategorisation(ProductCategory category, Unit suggestedUnit,
                                     String polishedTitle, String polishedDescription,
                                     List<String> suggestedTags, float confidenceScore) {
            this.category = category != null ? category : ProductCategory.UNKNOWN;
            this.suggestedUnit = suggestedUnit;
            this.polishedTitle = polishedTitle;
            this.polishedDescription = polishedDescription;
            this.suggestedTags = suggestedTags != null ? Collections.unmodifiableList(suggestedTags) : Collections.emptyList();
            this.confidenceScore = confidenceScore;
        }
    }

    public static final class AIError {
        public final ErrorCode code;
        public final String userMessage;
        public final String detail;

        public AIError(ErrorCode code, String userMessage, String detail) {
            this.code = code;
            this.userMessage = userMessage;
            this.detail = detail;
        }
        public static AIError of(ErrorCode code, String detail) {
            return new AIError(code, "An error occurred while communicating with the AI service.", detail);
        }
        public static AIError of(ErrorCode code, String userMessage, String detail) {
            return new AIError(code, userMessage, detail);
        }
    }

    public static final class Meta {
        public final String provider;
        public final long latencyMs;
        public final boolean fallbackUsed;

        public Meta(String provider, long latencyMs, boolean fallbackUsed) {
            this.provider = provider;
            this.latencyMs = latencyMs;
            this.fallbackUsed = fallbackUsed;
        }
    }

    public static abstract class AIResult<T> {
        public abstract boolean isSuccess();

        public static final class Success<T> extends AIResult<T> {
            private final T data;
            private final Confidence confidence;
            private final Meta meta;

            public Success(T data, Confidence confidence, Meta meta) {
                this.data = data;
                this.confidence = confidence;
                this.meta = meta;
            }
            @Override public boolean isSuccess() { return true; }
            public T data() { return data; }
            public Confidence confidence() { return confidence; }
            public Meta meta() { return meta; }
        }

        public static final class Failure<T> extends AIResult<T> {
            private final AIError error;
            private final Meta meta;

            public Failure(AIError error, Meta meta) {
                this.error = error;
                this.meta = meta;
            }
            @Override public boolean isSuccess() { return false; }
            public AIError error() { return error; }
            public Meta meta() { return meta; }
        }

        public static <T> AIResult<T> success(T data, Confidence confidence, Meta meta) {
            return new Success<>(data, confidence, meta);
        }
        public static <T> AIResult<T> failure(AIError error, Meta meta) {
            return new Failure<>(error, meta);
        }
    }

    // =========================================================================
    // 3. ASYNC CALLBACK INTERFACE
    // =========================================================================

    public interface AiCallback<T> {
        void onSuccess(T result);
        void onError(AIError error);
    }

    public interface AIService {
        AIResult<SearchQuery> parseSearch(String query);
        AIResult<PriceAdvice> advisePrice(PriceAdviceRequest request);
        AIResult<ProductCategorisation> categoriseProduct(ProductDraft draft);

        // Async Thread-Safe Variants for Android UI
        void parseSearchAsync(String query, AiCallback<SearchQuery> callback);
        void advisePriceAsync(PriceAdviceRequest request, AiCallback<PriceAdvice> callback);
        void categoriseProductAsync(ProductDraft draft, AiCallback<ProductCategorisation> callback);
    }

    // =========================================================================
    // 4. ANDROID HTTP GATEWAY ADAPTER (No java.net.http)
    // =========================================================================

    public static final class AndroidAnthropicGateway {
        private final String apiKey;
        private final String model;
        private final String endpoint;

        public AndroidAnthropicGateway(String apiKey, String model, String endpoint) {
            this.apiKey = apiKey;
            this.model = model;
            this.endpoint = endpoint != null ? endpoint : "https://api.anthropic.com/v1/messages";
        }

        public AIResult<String> generate(String systemPrompt, String userText, int timeoutMs) {
            long start = System.currentTimeMillis();
            HttpURLConnection conn = null;
            try {
                URL url = new URL(endpoint);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(timeoutMs);
                conn.setReadTimeout(timeoutMs);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("x-api-key", apiKey);
                conn.setRequestProperty("anthropic-version", "2023-06-01");
                conn.setDoOutput(true);

                String jsonBody = "{"
                        + "\"model\":\"" + model + "\","
                        + "\"max_tokens\":400,"
                        + "\"system\":\"" + escapeJson(systemPrompt) + "\","
                        + "\"messages\":[{\"role\":\"user\",\"content\":\"" + escapeJson(userText) + "\"}]"
                        + "}";

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }

                int statusCode = conn.getResponseCode();
                if (statusCode == 200) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                        return AIResult.success(sb.toString(), Confidence.HIGH, new Meta("anthropic", System.currentTimeMillis() - start, false));
                    }
                } else {
                    return AIResult.failure(AIError.of(ErrorCode.PROVIDER_UNAVAILABLE, "HTTP " + statusCode),
                            new Meta("anthropic", System.currentTimeMillis() - start, false));
                }
            } catch (Exception ex) {
                return AIResult.failure(AIError.of(ErrorCode.PROVIDER_UNAVAILABLE, ex.getLocalizedMessage()),
                        new Meta("anthropic", System.currentTimeMillis() - start, false));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        private String escapeJson(String raw) {
            if (raw == null) return "";
            return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
        }
    }

    // =========================================================================
    // 5. FR4 LOCAL SEARCH PARSER ENGINE
    // =========================================================================

    public static final class LocalSearchParser {
        private static final String UNIT_WORDS = "kilograms?|kgs?|grams?|g|litres?|liters?|l|millilitres?|milliliters?|ml|pieces?|pcs?|units?|dozens?|bags?|boxes|box|bunches|bunch|heaps?|tins?|buckets?";
        private static final Pattern QUANTITY = Pattern.compile("(?<![\\p{L}\\d.])(\\d+(?:\\.\\d+)?)\\s*(" + UNIT_WORDS + ")\\b", Pattern.CASE_INSENSITIVE);
        private static final Pattern PER_UNIT = Pattern.compile("(?:per\\s+|/\\s*)(" + UNIT_WORDS + ")\\b", Pattern.CASE_INSENSITIVE);
        private static final Pattern PRICE_UNDER = Pattern.compile(
                "(?:under|below|less than|max|cheaper than|up to)\\s*(?:zmw|k)?\\s*(\\d+(?:\\.\\d{1,2})?)",
                Pattern.CASE_INSENSITIVE
        );
        private static final Pattern PRICE_BETWEEN = Pattern.compile(
                "(?:between|from)?\\s*(?:zmw|k)?\\s*(\\d+(?:\\.\\d{1,2})?)\\s*(?:to|-|and)\\s*(?:zmw|k)?\\s*(\\d+(?:\\.\\d{1,2})?)",
                Pattern.CASE_INSENSITIVE
        );

        private static final String AMOUNT = "([0-9]+(?:\\.[0-9]{1,2})?)(?![\\d.])";
        private static final Pattern BUDGET_ONLY = Pattern.compile(
                "(?i)^(?:(?:my\\s+)?budget\\s*(?:is\\s+|[:=]\\s*)?)?(?:zmw\\s*|k\\s*)?" + AMOUNT + "(?:\\s+kwacha)?$");
        private static final Pattern CURRENCY_AMOUNT = Pattern.compile(
                "(?i)\\b(?:zmw|k)\\s*" + AMOUNT + "\\b|\\b" + AMOUNT + "\\s+kwacha\\b");
        private static final Pattern COUNT_WORD = Pattern.compile(
                "(?i)\\b(one|two|three|four|five|six|seven|eight|nine|ten)(?=\\s+(?:" + UNIT_WORDS
                        + "|baskets?|bowls?|totes?|necklaces?|shirts?)\\b)");
        private static final Pattern COUNTED_PRODUCT = Pattern.compile(
                "(?i)\\b(\\d+)\\s+(baskets?|bowls?|totes?|necklaces?|shirts?)(?=\\b)"
                        + "|\\b(\\d+)\\s+(bags?)(?=\\s*(?:$|(?:for|under|below|at|with|up|total|budget|zmw|kwacha|or)\\b))");

        private static String normalizeCounts(String text) {
            List<String> numbers = Arrays.asList("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten");
            Matcher words = COUNT_WORD.matcher(text);
            StringBuffer normalized = new StringBuffer();
            while (words.find()) {
                words.appendReplacement(normalized, String.valueOf(numbers.indexOf(words.group(1).toLowerCase(Locale.ROOT)) + 1));
            }
            words.appendTail(normalized);
            Matcher counted = COUNTED_PRODUCT.matcher(normalized.toString());
            StringBuffer items = new StringBuffer();
            while (counted.find()) {
                String quantity = counted.group(1) != null ? counted.group(1) : counted.group(3);
                String product = counted.group(2) != null ? counted.group(2) : counted.group(4);
                counted.appendReplacement(items, quantity + " pieces " + product);
            }
            counted.appendTail(items);
            return items.toString();
        }

        public AIResult<SearchQuery> parse(String text) {
            long start = System.currentTimeMillis();
            if (text == null || text.trim().isEmpty()) {
                return AIResult.failure(AIError.of(ErrorCode.INVALID_INPUT, "Please enter a search query.", "blank query"),
                        new Meta("local-rules", 0, false));
            }

            String working = normalizeCounts(text.trim().replaceAll("(?<=\\d),(?=\\d{3}\\b)", ""));
            String lower = working.toLowerCase(Locale.ROOT);

            BigDecimal minPrice = null;
            BigDecimal maxPrice = null;
            BigDecimal quantity = null;
            Unit unit = null;
            List<Clarification> clarifications = new ArrayList<>();
            Matcher perUnit = PER_UNIT.matcher(working);
            boolean perUnitPrice = perUnit.find();
            if (perUnitPrice) {
                unit = Unit.parse(perUnit.group(1)).orElse(null);
                working = perUnit.replaceAll(" ");
            }
            Matcher quantityMatcher = QUANTITY.matcher(working);
            if (quantityMatcher.find()) {
                quantity = new BigDecimal(quantityMatcher.group(1));
                Unit quantityUnit = Unit.parse(quantityMatcher.group(2)).orElse(null);
                if (unit != null && quantityUnit != unit) clarifications.add(new Clarification("unit", "Use the same unit for the quantity and unit-price budget."));
                unit = quantityUnit;
                working = quantityMatcher.replaceFirst(" ");
                if (quantity.signum() <= 0) clarifications.add(new Clarification("quantity", "Enter a quantity greater than zero."));
            }

            Matcher betweenMatcher = PRICE_BETWEEN.matcher(working);
            if (betweenMatcher.find()) {
                try {
                    minPrice = new BigDecimal(betweenMatcher.group(1));
                    maxPrice = new BigDecimal(betweenMatcher.group(2));
                    working = betweenMatcher.replaceFirst("");
                } catch (Exception ignored) {}
            } else {
                Matcher underMatcher = PRICE_UNDER.matcher(working);
                if (underMatcher.find()) {
                    try {
                        maxPrice = new BigDecimal(underMatcher.group(1));
                        working = underMatcher.replaceFirst("");
                    } catch (Exception ignored) {}
                }
            }

            if (maxPrice == null) {
                Matcher budgetOnly = BUDGET_ONLY.matcher(working.trim());
                Matcher currencyAmount = CURRENCY_AMOUNT.matcher(working);
                if (budgetOnly.matches()) {
                    maxPrice = new BigDecimal(budgetOnly.group(1));
                    working = "";
                } else if (currencyAmount.find()) {
                    String amount = currencyAmount.group(1) == null ? currencyAmount.group(2) : currencyAmount.group(1);
                    maxPrice = new BigDecimal(amount);
                    working = currencyAmount.replaceFirst(" ");
                }
            }
            if (maxPrice != null && (maxPrice.signum() <= 0 || minPrice != null && minPrice.compareTo(maxPrice) > 0)) {
                clarifications.add(new Clarification("budget", "Enter a positive budget and put the lower amount first."));
            }

            if (Pattern.compile("(?<![\\p{L}\\d])\\d+(?:\\.\\d+)?(?![\\p{L}\\d])").matcher(working).find()) {
                clarifications.add(new Clarification("quantity", "Please include a selling unit, for example 10 kg rice or 2 pieces."));
            }
            if (Pattern.compile("(?i)\\b(bemba|nyanja|tonga|lozi|shona|zulu|translate)\\b").matcher(lower).find()) {
                clarifications.add(new Clarification("language", "The current guide supports English. Please search in English or ask the seller for language assistance."));
                working = working.replaceAll("(?i)\\b(bemba|nyanja|tonga|lozi|shona|zulu|translate)\\b", " ");
            }
            ProductCategory category = detectCategory(lower);
            List<String> keywords = extractKeywords(working);

            SearchQuery query = new SearchQuery(
                    text,
                    keywords,
                    category,
                    minPrice,
                    maxPrice,
                    perUnitPrice ? PriceBasis.PER_UNIT : maxPrice != null ? PriceBasis.TOTAL : PriceBasis.UNSPECIFIED,
                    "ZMW",
                    quantity,
                    unit,
                    extractLocation(lower),
                    lower.contains("cheap") ? SortOrder.PRICE_ASC : SortOrder.RELEVANCE,
                    clarifications
            );

            return AIResult.success(query, Confidence.LOW, new Meta("local-rules", System.currentTimeMillis() - start, false));
        }

        private ProductCategory detectCategory(String lower) {
            if (lower.contains("tomato") || lower.contains("onion") || lower.contains("corn") || lower.contains("produce") || lower.contains("fruit")) return ProductCategory.PRODUCE;
            if (MarketConnectAiService.containsWord(lower, "rice") || MarketConnectAiService.containsWord(lower, "meal") || MarketConnectAiService.containsWord(lower, "sugar") || lower.contains("groceries")) return ProductCategory.GROCERIES;
            if (lower.contains("kapenta") || lower.contains("fish") || lower.contains("chicken") || lower.contains("beef") || lower.contains("meat")) return ProductCategory.MEAT_AND_FISH;
            if (lower.contains("shirt") || lower.contains("dress") || lower.contains("bag") || lower.contains("chitenge") || lower.contains("shoes")) return ProductCategory.CLOTHING;
            if (lower.contains("phone") || lower.contains("charger") || lower.contains("tv") || lower.contains("radio") || lower.contains("laptop")) return ProductCategory.ELECTRONICS;
            if (lower.contains("bowl") || lower.contains("basket") || lower.contains("wood") || lower.contains("chair") || lower.contains("decor")) return ProductCategory.HOME_DECOR;
            return ProductCategory.UNKNOWN;
        }

        private String extractLocation(String lower) {
            if (lower.contains("soweto")) return "Soweto Market, Lusaka";
            if (lower.contains("matero")) return "Matero, Lusaka";
            if (lower.contains("kamwala")) return "Kamwala, Lusaka";
            return null;
        }

        private List<String> extractKeywords(String working) {
            String clean = working.replaceAll("(?i)\\b(where|what|can|i|my|is|have|find|me|show|please|buy|want|need|price|of|cheap|cheapest|under|below|for|zmw|kwacha|k|in stock|in|at|soweto|lusaka|matero|kamwala|total|budget|with|from|by|a|an|the|looking|up|to|only|available)\\b", " ")
                    .replaceAll("[^\\p{L}\\p{N}]+", " ")
                    .trim();
            if (clean.isEmpty()) return Collections.emptyList();
            return Arrays.asList(clean.split(" "));
        }
    }

    // =========================================================================
    // 6. DEFAULT COMBINED SERVICE IMPLEMENTATION WITH MAIN THREAD ASYNC
    // =========================================================================

    public static final class DefaultAIService implements AIService {
        private final LocalSearchParser localParser = new LocalSearchParser();
        private final ExecutorService executor = Executors.newSingleThreadExecutor();
        private final Handler mainHandler = new Handler(Looper.getMainLooper());

        @Override
        public AIResult<SearchQuery> parseSearch(String query) {
            return localParser.parse(query);
        }

        @Override
        public AIResult<PriceAdvice> advisePrice(PriceAdviceRequest request) {
            return AIResult.failure(AIError.of(ErrorCode.UNSUPPORTED,
                    "Insufficient comparable listing data. Open Market Guide to compare actual offers with the same selling unit.",
                    "Price advice requires actual active listings and their update dates."), new Meta("local-rules", 0, false));
        }

        @Override
        public AIResult<ProductCategorisation> categoriseProduct(ProductDraft draft) {
            String title = draft != null && draft.title != null ? draft.title : "";
            String desc = draft != null && draft.description != null ? draft.description : "";
            String img = draft != null && draft.imageUrl != null ? draft.imageUrl : "";
            String full = (title + " " + desc + " " + img).toLowerCase(Locale.ROOT);

            ProductCategory cat = ProductCategory.UNKNOWN;
            Unit unit = Unit.PIECE;

            if (full.contains("shirt") || full.contains("chitenge") || full.contains("dress") || full.contains("bag") || full.contains("shoe") || full.contains("fashion")) {
                cat = ProductCategory.CLOTHING;
                unit = Unit.PIECE;
            } else if (full.contains("coffee") || full.contains("tomato") || full.contains("beans") || full.contains("corn") || full.contains("produce") || full.contains("fruit") || full.contains("veg")) {
                cat = ProductCategory.PRODUCE;
                unit = Unit.KG;
            } else if (containsWord(full, "rice") || containsWord(full, "meal") || containsWord(full, "sugar") || containsWord(full, "oil") || full.contains("grocer")) {
                cat = ProductCategory.GROCERIES;
                unit = Unit.BAG;
            } else if (full.contains("kapenta") || full.contains("fish") || full.contains("chicken") || full.contains("beef") || full.contains("meat")) {
                cat = ProductCategory.MEAT_AND_FISH;
                unit = Unit.KG;
            } else if (full.contains("phone") || full.contains("charger") || full.contains("tv") || full.contains("laptop") || full.contains("tech")) {
                cat = ProductCategory.ELECTRONICS;
                unit = Unit.PIECE;
            } else if (full.contains("bowl") || full.contains("basket") || full.contains("wood") || full.contains("decor") || full.contains("chair") || full.contains("pottery")) {
                cat = ProductCategory.HOME_DECOR;
                unit = Unit.PIECE;
            }

            ProductCategorisation res = new ProductCategorisation(
                    cat, unit, title.trim(), desc.trim(),
                    Collections.emptyList(), 0f
            );
            return AIResult.success(res, Confidence.LOW, new Meta("local-categorizer", 0, false));
        }

        @Override
        public void parseSearchAsync(String query, AiCallback<SearchQuery> callback) {
            executor.execute(() -> {
                AIResult<SearchQuery> res = parseSearch(query);
                mainHandler.post(() -> dispatch(res, callback));
            });
        }

        @Override
        public void advisePriceAsync(PriceAdviceRequest request, AiCallback<PriceAdvice> callback) {
            executor.execute(() -> {
                AIResult<PriceAdvice> res = advisePrice(request);
                mainHandler.post(() -> dispatch(res, callback));
            });
        }

        @Override
        public void categoriseProductAsync(ProductDraft draft, AiCallback<ProductCategorisation> callback) {
            executor.execute(() -> {
                AIResult<ProductCategorisation> res = categoriseProduct(draft);
                mainHandler.post(() -> dispatch(res, callback));
            });
        }

        private <T> void dispatch(AIResult<T> result, AiCallback<T> callback) {
            if (callback == null) return;
            if (result instanceof AIResult.Success<T> ok) {
                callback.onSuccess(ok.data());
            } else if (result instanceof AIResult.Failure<T> fail) {
                callback.onError(fail.error());
            }
        }
    }
}
