package com.moovpark.moovparkbackend.assessment;

import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Aggregation;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ClassRule;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Classification;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Component;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ComponentMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.InputMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ItemType;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Level;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.RoundMode;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.RoundStage;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Rounding;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Scale;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ScaleKind;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Engine tính điểm của khung đánh giá (docs/HOC_BA_DIEN_TU_PLAN.md H2, §3.5, §4.2): service thuần, không đụng DB, không đọc đồng
 * hồ — cùng khung + cùng dữ liệu nhập luôn ra cùng kết quả (BigDecimal, làm tròn theo khung).
 *
 * <p>Đầu vào là dữ liệu giáo viên nhập ({@link Entry}) cộng giá trị hệ thống ({@code autoValues}); đầu ra là điểm / mức của MỌI
 * mục và xếp loại. Client không bao giờ gửi điểm tổng hay xếp loại (luật 9): chỉ có engine này tính chúng.</p>
 *
 * <p>Thứ tự tính: các mục sắp theo phụ thuộc (mục cha sau con; mục tính bằng biểu thức sau những mục nó đọc). Vòng tham chiếu
 * là lỗi của khung — {@link FrameworkValidator} chặn lúc công bố, engine ném {@link IllegalStateException} nếu vẫn gặp.</p>
 */
public final class AssessmentEngine {

    private static final int DIV_SCALE = 10;

    public enum Status {
        /** Có đủ dữ liệu để tính. */
        COMPLETE,
        /** Thiếu dữ liệu bắt buộc — chưa tính được. */
        INCOMPLETE,
        /** Không áp dụng (mục không bắt buộc chưa chấm, nhận xét). */
        NOT_APPLICABLE
    }

    /**
     * Một lần chấm của giáo viên. {@code component} null khi mục không chia cột; {@code seq} là thứ tự bài trong cột (1, 2…);
     * {@code weight} null = 1 (dùng cho cách cộng PER_ENTRY).
     */
    public record Entry(String item, String component, int seq, BigDecimal score, String level, BigDecimal weight) {
        public static Entry score(String item, BigDecimal score) {
            return new Entry(item, null, 1, score, null, null);
        }

        public static Entry component(String item, String component, int seq, BigDecimal score) {
            return new Entry(item, component, seq, score, null, null);
        }

        public static Entry level(String item, String level) {
            return new Entry(item, null, 1, null, level, null);
        }
    }

    /** Kết quả một mục. {@code points} là giá trị số của mức (GPA…); {@code counts} false thì không vào trung bình. */
    public record ItemResult(String code, BigDecimal score, String level, BigDecimal points, Status status, boolean counts) {
        static ItemResult incomplete(String code) {
            return new ItemResult(code, null, null, null, Status.INCOMPLETE, false);
        }

        static ItemResult notApplicable(String code) {
            return new ItemResult(code, null, null, null, Status.NOT_APPLICABLE, false);
        }
    }

    public record ClassificationResult(String set, String level, Map<String, String> label, boolean promote) {}

    public record Output(Map<String, ItemResult> items, Map<String, ClassificationResult> classifications) {}

    /** Giá trị của kỳ khác cùng năm (cho biểu thức {@code period}); null nếu chưa có. */
    public interface PeriodValues {
        ItemResult valueOf(String periodCode, String itemCode);
    }

    public record Input(List<Entry> entries, Map<String, BigDecimal> autoValues, PeriodValues periods) {
        public Input {
            entries = entries == null ? List.of() : entries;
            autoValues = autoValues == null ? Map.of() : autoValues;
        }

        public static Input of(List<Entry> entries) {
            return new Input(entries, Map.of(), null);
        }
    }

    // ═════════════════════════════════ tính ═════════════════════════════════

    public Output compute(Definition definition, Input input) {
        Run run = new Run(definition, input);
        return run.execute();
    }

    private static final class Run implements ExpressionEvaluator.Context {
        private final Definition def;
        private final Input input;
        private final Map<String, Item> items = new LinkedHashMap<>();
        private final Map<String, String> parentOf = new HashMap<>();
        private final Map<String, ItemResult> results = new LinkedHashMap<>();
        private final Map<String, List<Entry>> entriesByItem = new HashMap<>();
        private final ExpressionEvaluator evaluator;

        Run(Definition def, Input input) {
            this.def = def;
            this.input = input;
            for (Item root : def.items()) flatten(root, null);
            for (Entry entry : input.entries()) {
                entriesByItem.computeIfAbsent(entry.item(), k -> new ArrayList<>()).add(entry);
            }
            this.evaluator = new ExpressionEvaluator(def, this);
        }

        private void flatten(Item item, String parent) {
            if (items.putIfAbsent(item.code(), item) != null) {
                throw new IllegalStateException("Duplicate item code '" + item.code() + "'.");
            }
            if (parent != null) parentOf.put(item.code(), parent);
            for (Item child : item.children()) flatten(child, item.code());
        }

        Output execute() {
            for (String code : order()) {
                results.put(code, computeItem(items.get(code)));
            }
            Map<String, ClassificationResult> classes = new LinkedHashMap<>();
            for (Classification set : def.classifications()) {
                for (ClassRule rule : set.rules()) {
                    if (evaluator.evaluateCondition(rule.when())) {
                        classes.put(set.code(), new ClassificationResult(set.code(), rule.level(), rule.label(), rule.promotes()));
                        break;
                    }
                }
            }
            return new Output(results, classes);
        }

        // ───────────── thứ tự tính (sắp xếp tô-pô) ─────────────

        private List<String> order() {
            Map<String, Set<String>> deps = new LinkedHashMap<>();
            for (Item item : items.values()) deps.put(item.code(), dependenciesOf(item));
            List<String> sorted = new ArrayList<>();
            Set<String> done = new LinkedHashSet<>();
            Deque<String> stack = new ArrayDeque<>();
            for (String code : items.keySet()) visit(code, deps, done, stack, sorted);
            return sorted;
        }

        private void visit(String code, Map<String, Set<String>> deps, Set<String> done, Deque<String> stack, List<String> out) {
            if (done.contains(code)) return;
            if (stack.contains(code)) throw new IllegalStateException("Circular reference through item '" + code + "'.");
            stack.push(code);
            for (String dep : deps.getOrDefault(code, Set.of())) {
                if (items.containsKey(dep)) visit(dep, deps, done, stack, out);
            }
            stack.pop();
            done.add(code);
            out.add(code);
        }

        private Set<String> dependenciesOf(Item item) {
            Set<String> deps = new LinkedHashSet<>();
            boolean readsExpression = item.type() == ItemType.COMPUTED || aggregation(item) == Aggregation.EXPRESSION;
            if (item.type() == ItemType.GROUP && aggregation(item) != Aggregation.MANUAL) {
                item.children().forEach(c -> deps.add(c.code()));
            }
            if (readsExpression && item.expression() != null) {
                ExpressionEvaluator.Refs refs = ExpressionEvaluator.references(item.expression());
                deps.addAll(refs.items());
                refs.childGroups().forEach(g -> childrenOf(g).forEach(deps::add));
                refs.tags().forEach(t -> withTag(t).forEach(deps::add));
            }
            return deps;
        }

        // ───────────── Context cho biểu thức ─────────────

        @Override
        public ItemResult result(String itemCode) {
            return results.get(itemCode);
        }

        @Override
        public List<String> children(String itemCode) {
            return childrenOf(itemCode);
        }

        private List<String> childrenOf(String itemCode) {
            Item item = items.get(itemCode);
            return item == null ? List.of() : item.children().stream().map(Item::code).toList();
        }

        @Override
        public List<String> withTag(String tag) {
            return items.values().stream().filter(i -> i.tags().contains(tag)).map(Item::code).toList();
        }

        @Override
        public ItemResult period(String periodCode, String itemCode) {
            return input.periods() == null ? null : input.periods().valueOf(periodCode, itemCode);
        }

        // ───────────── từng loại mục ─────────────

        private ItemResult computeItem(Item item) {
            return switch (item.type() == null ? ItemType.GRADED : item.type()) {
                case COMMENT -> ItemResult.notApplicable(item.code());
                case AUTO -> computeAuto(item);
                case COMPUTED -> computeExpression(item);
                case GROUP -> computeGroup(item);
                case GRADED -> computeGraded(item);
            };
        }

        private ItemResult missing(Item item) {
            return item.isRequired() ? ItemResult.incomplete(item.code()) : ItemResult.notApplicable(item.code());
        }

        private ItemResult computeAuto(Item item) {
            BigDecimal value = input.autoValues().get(item.code());
            return value == null ? missing(item) : fromScore(item, round(item, value));
        }

        private ItemResult computeExpression(Item item) {
            if (item.expression() == null) return missing(item);
            Object value = evaluator.evaluate(item.expression());
            if (value == null) return missing(item);
            // Biểu thức quy đổi (convert) có thể ra thẳng một mã mức, ví dụ % → chữ cái.
            if (value instanceof String levelCode) return fromLevel(item, scaleOf(item), levelCode);
            if (value instanceof BigDecimal number) return fromScore(item, round(item, number));
            throw new ExpressionEvaluator.ExpressionException("The expression of '" + item.code() + "' must produce a number or a level.");
        }

        private ItemResult computeGraded(Item item) {
            List<Entry> entries = entriesByItem.getOrDefault(item.code(), List.of());
            if (entries.isEmpty()) return missing(item);
            InputMode mode = item.inputMode() == null ? InputMode.SCORE : item.inputMode();
            Scale scale = scaleOf(item);

            if (mode == InputMode.LEVEL || mode == InputMode.CHECK) {
                Entry latest = entries.stream().filter(e -> e.level() != null)
                        .max(Comparator.comparingInt(Entry::seq)).orElse(null);
                return latest == null ? missing(item) : fromLevel(item, scale, latest.level());
            }

            BigDecimal score = scoreOf(item, entries);
            if (score == null) return ItemResult.incomplete(item.code());
            score = round(item, score);
            if (mode == InputMode.SCORE_AND_LEVEL) {
                String chosen = entries.stream().filter(e -> e.level() != null)
                        .max(Comparator.comparingInt(Entry::seq)).map(e -> e.level()).orElse(null);
                if (chosen != null) {
                    Level level = scale == null ? null : scale.level(chosen).orElse(null);
                    return new ItemResult(item.code(), clean(score), chosen, level == null ? null : level.points(),
                            Status.COMPLETE, level == null || level.counts());
                }
            }
            return fromScore(item, score);
        }

        private ItemResult computeGroup(Item item) {
            Aggregation aggregation = aggregation(item);
            if (aggregation == Aggregation.MANUAL) return computeGraded(item);
            if (aggregation == Aggregation.EXPRESSION) return computeExpression(item);

            List<BigDecimal> values = new ArrayList<>();
            List<BigDecimal> weights = new ArrayList<>();
            ItemResult worst = null;
            Level worstLevel = null;
            for (Item child : item.children()) {
                ItemResult r = results.get(child.code());
                if (r == null || child.type() == ItemType.COMMENT) continue;
                if (r.status() == Status.INCOMPLETE) {
                    if (child.isRequired()) return ItemResult.incomplete(item.code());
                    continue;
                }
                if (r.status() != Status.COMPLETE || !r.counts()) continue;
                if (aggregation == Aggregation.WORST_LEVEL) {
                    Scale cs = scaleOf(child);
                    Level level = cs == null || r.level() == null ? null : cs.level(r.level()).orElse(null);
                    if (level != null && level.points() != null
                            && (worstLevel == null || isWorse(cs, level, worstLevel))) {
                        worst = r;
                        worstLevel = level;
                    }
                    continue;
                }
                BigDecimal value = r.score() != null ? r.score() : r.points();
                if (value == null) continue;
                values.add(value);
                weights.add(switch (aggregation) {
                    case WEIGHTED -> orOne(child.weight());
                    case CREDIT_WEIGHTED -> orOne(child.credits());
                    default -> BigDecimal.ONE;
                });
            }

            if (aggregation == Aggregation.WORST_LEVEL) {
                if (worst == null) return missing(item);
                return new ItemResult(item.code(), null, worstLevel.code(), worstLevel.points(), Status.COMPLETE,
                        worstLevel.counts());
            }
            if (values.isEmpty()) return missing(item);
            BigDecimal value = switch (aggregation) {
                case SUM -> values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                case MIN -> values.stream().min(BigDecimal::compareTo).orElseThrow();
                case MAX -> values.stream().max(BigDecimal::compareTo).orElseThrow();
                case MEDIAN -> ExpressionEvaluator.median(values);
                default -> weightedMean(values, weights);
            };
            if (value == null) return ItemResult.incomplete(item.code());
            return fromScore(item, round(item, value));
        }

        // ───────────── điểm của mục chấm (cột điểm) ─────────────

        private BigDecimal scoreOf(Item item, List<Entry> entries) {
            if (item.components().isEmpty()) {
                return mean(entries.stream().filter(e -> e.score() != null).toList());
            }
            ComponentMode mode = item.componentMode() == null ? ComponentMode.COMPONENT_PERCENT : item.componentMode();
            List<BigDecimal> values = new ArrayList<>();
            List<BigDecimal> weights = new ArrayList<>();
            List<Entry> keptAll = new ArrayList<>();
            for (Component component : item.components()) {
                List<Entry> raw = entries.stream()
                        .filter(e -> component.code().equals(e.component()) && e.score() != null)
                        .sorted(Comparator.comparingInt(Entry::seq)).toList();
                int min = component.minCount() == null ? 0 : component.minCount();
                boolean enough = !raw.isEmpty() && raw.size() >= min;
                if (!enough) {
                    if (Boolean.TRUE.equals(component.required())) return null;
                    continue;
                }
                List<Entry> kept = keep(component, raw);
                keptAll.addAll(kept);
                if (mode == ComponentMode.COMPONENT_PERCENT) {
                    BigDecimal avg = mean(kept);
                    if (avg == null) continue;
                    if (stage(item) == RoundStage.PER_COMPONENT) avg = round(item, avg);
                    values.add(avg);
                    weights.add(orOne(component.weight()));
                }
            }
            return mode == ComponentMode.PER_ENTRY ? mean(keptAll) : weightedMean(values, weights);
        }

        /** latestOnly → bài mới nhất; dropLowestN → bỏ N bài thấp nhất; bestN → chỉ N bài cao nhất. */
        private List<Entry> keep(Component component, List<Entry> sortedBySeq) {
            List<Entry> kept = new ArrayList<>(sortedBySeq);
            if (Boolean.TRUE.equals(component.latestOnly())) {
                return List.of(kept.get(kept.size() - 1));
            }
            if (component.dropLowestN() != null && component.dropLowestN() > 0) {
                int drop = Math.min(component.dropLowestN(), kept.size() - 1);
                for (int i = 0; i < drop; i++) {
                    Entry lowest = kept.stream().min(Comparator.comparing((Entry e) -> e.score())).orElseThrow();
                    kept.remove(lowest);
                }
            }
            if (component.bestN() != null && component.bestN() > 0 && kept.size() > component.bestN()) {
                kept.sort(Comparator.comparing((Entry e) -> e.score()).reversed());
                return new ArrayList<>(kept.subList(0, component.bestN()));
            }
            return kept;
        }

        // ───────────── dựng kết quả ─────────────

        private ItemResult fromScore(Item item, BigDecimal score) {
            Scale scale = scaleOf(item);
            Level level = deriveLevel(scale, score);
            return new ItemResult(item.code(), clean(score), level == null ? null : level.code(),
                    level == null ? null : level.points(), Status.COMPLETE, level == null || level.counts());
        }

        private ItemResult fromLevel(Item item, Scale scale, String levelCode) {
            Level level = scale == null ? null : scale.level(levelCode).orElse(null);
            BigDecimal points = level == null ? null : level.points();
            return new ItemResult(item.code(), points == null ? null : clean(points), levelCode, points, Status.COMPLETE,
                    level == null || level.counts());
        }

        private Scale scaleOf(Item item) {
            return item.scale() == null ? null : def.scale(item.scale()).orElse(null);
        }

        private static Aggregation aggregation(Item item) {
            return item.aggregation() == null ? Aggregation.AVERAGE : item.aggregation();
        }

        // ───────────── làm tròn ─────────────

        private Rounding roundingOf(Item item) {
            return item.rounding() != null ? item.rounding() : def.rounding();
        }

        private RoundStage stage(Item item) {
            Rounding r = roundingOf(item);
            return r == null || r.stage() == null ? RoundStage.PER_ITEM : r.stage();
        }

        /** Làm tròn kết quả của một mục theo cấu hình; FINAL_ONLY chỉ làm tròn mục gốc. */
        private BigDecimal round(Item item, BigDecimal value) {
            Rounding r = roundingOf(item);
            if (r == null || (r.step() == null && r.decimals() == null)) return value;
            if (stage(item) == RoundStage.FINAL_ONLY && parentOf.containsKey(item.code())) return value;
            return AssessmentEngine.round(value, r.step(), r.decimals(), r.mode());
        }
    }

    // ═════════════════════════════════ tiện ích ═════════════════════════════════

    /**
     * Làm tròn {@code value} về bội của {@code step} (nếu có), rồi về {@code decimals} chữ số thập phân. IELTS: bước 0,5
     * HALF_UP cho 6,25 → 6,5 và 6,75 → 7,0.
     */
    public static BigDecimal round(BigDecimal value, BigDecimal step, Integer decimals, RoundMode mode) {
        RoundingMode rm = switch (mode == null ? RoundMode.HALF_UP : mode) {
            case HALF_UP -> RoundingMode.HALF_UP;
            case HALF_EVEN -> RoundingMode.HALF_EVEN;
            case UP -> RoundingMode.UP;
            case DOWN -> RoundingMode.DOWN;
        };
        BigDecimal result = value;
        if (step != null && step.signum() > 0) {
            result = value.divide(step, 0, rm).multiply(step);
        }
        if (decimals != null) {
            result = result.setScale(decimals, rm);
        } else if (step != null) {
            result = result.setScale(Math.max(step.stripTrailingZeros().scale(), 0), rm);
        }
        return result;
    }

    /** Mức tương ứng một điểm trên thang có khoảng điểm: mức có rangeMin cao nhất mà điểm còn nằm trong khoảng. */
    static Level deriveLevel(Scale scale, BigDecimal score) {
        if (scale == null || scale.kind() != ScaleKind.ORDINAL || score == null) return null;
        Level best = null;
        for (Level level : scale.levels()) {
            if (level.rangeMin() == null && level.rangeMax() == null) continue;
            boolean above = level.rangeMin() == null || score.compareTo(level.rangeMin()) >= 0;
            boolean below = level.rangeMax() == null || score.compareTo(level.rangeMax()) <= 0;
            if (!above || !below) continue;
            if (best == null || (level.rangeMin() != null
                    && (best.rangeMin() == null || level.rangeMin().compareTo(best.rangeMin()) > 0))) {
                best = level;
            }
        }
        return best;
    }

    /** {@code a} kém hơn {@code b} theo hướng của thang (so bằng points). */
    private static boolean isWorse(Scale scale, Level a, Level b) {
        int c = a.points().compareTo(b.points());
        return scale.lowerIsBetter() ? c > 0 : c < 0;
    }

    private static BigDecimal mean(List<Entry> entries) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (Entry entry : entries) {
            BigDecimal weight = orOne(entry.weight());
            sum = sum.add(entry.score().multiply(weight));
            totalWeight = totalWeight.add(weight);
        }
        return totalWeight.signum() == 0 ? null : sum.divide(totalWeight, DIV_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal weightedMean(List<BigDecimal> values, List<BigDecimal> weights) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (int i = 0; i < values.size(); i++) {
            sum = sum.add(values.get(i).multiply(weights.get(i)));
            totalWeight = totalWeight.add(weights.get(i));
        }
        return totalWeight.signum() == 0 ? null : sum.divide(totalWeight, DIV_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal orOne(BigDecimal value) {
        return value == null ? BigDecimal.ONE : value;
    }

    /** Bỏ số 0 thừa ở cuối: 7.0000000000 → 7, 6.50 → 6.5. */
    static BigDecimal clean(BigDecimal value) {
        if (value == null) return null;
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
