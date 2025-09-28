package com.atomiq.exec.nlp;

import com.atomiq.exec.model.CucumberProject;

import java.lang.reflect.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Lightweight NLP that avoids Spark/Spark NLP so the project compiles on JDK 17.
 * It extracts text heuristically from the provided CucumberProject via reflection
 * (names, titles, messages, tags) and returns the most frequent keywords.
 */
public class NlpAnalyzer {

    /** Result POJO */
    public static class Analysis {
        public List<String> keywords = new ArrayList<>();

        public static Analysis empty() {
            return new Analysis();
        }
    }

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            // common English stopwords + a few testing words that add little signal
            "the","a","an","and","or","but","if","then","else","for","to","of","in","on","at","by","with","from",
            "as","is","are","was","were","be","been","being","it","its","this","that","these","those","you","your",
            "we","our","they","their","i","me","my","he","she","his","her","them","there","here","not","no","yes",
            "do","does","did","done","can","could","should","would","will","may","might","have","has","had",
            "when","where","why","how","than","into","over","under","again","once","only","also",
            // testing/reporting noise terms
            "test","tests","testing","case","cases","step","steps","scenario","scenarios","feature","features",
            "given","when","then","and","but","background","fail","failed","failure","pass","passed","status",
            "error","errors","exception","message","stacktrace","run","runs","execution","executed","build"
    ));

    /** Public API expected by callers elsewhere. */
    public static Analysis analyze(CucumberProject project) {
        List<String> texts = extractTexts(project);
        if (texts.isEmpty()) {
            return Analysis.empty();
        }
        return computeKeywords(texts, 30);
    }

    /** Compute top-N keywords from free text. */
    private static Analysis computeKeywords(List<String> texts, int topN) {
        Map<String, Integer> freq = new HashMap<>();

        for (String t : texts) {
            if (t == null) continue;
            // tokenize to words/numbers, lower-case
            String[] toks = t.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
            String prev = null;
            for (String w : toks) {
                if (w.length() < 3 || STOPWORDS.contains(w)) {
                    prev = null; // don't form bigram across stopwords
                    continue;
                }
                freq.merge(w, 1, Integer::sum);

                // simple bigrams for phrases
                if (prev != null) {
                    String bigram = prev + " " + w;
                    freq.merge(bigram, 1, Integer::sum);
                }
                prev = w;
            }
        }

        List<String> top = freq.entrySet().stream()
                // prefer longer phrases slightly
                .sorted((a, b) -> {
                    int cmp = Integer.compare(b.getValue(), a.getValue());
                    if (cmp != 0) return cmp;
                    return Integer.compare(b.getKey().length(), a.getKey().length());
                })
                .limit(topN)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        Analysis a = new Analysis();
        a.keywords = top;
        return a;
    }

    /**
     * Heuristically extract useful strings from a CucumberProject without depending
     * on its concrete model types. This keeps the module independent of Spark/Spark NLP.
     */
    private static List<String> extractTexts(Object root) {
        List<String> out = new ArrayList<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());

        Deque<Object> stack = new ArrayDeque<>();
        if (root != null) stack.push(root);

        while (!stack.isEmpty()) {
            Object cur = stack.pop();
            if (cur == null || seen.contains(cur)) continue;
            seen.add(cur);

            if (cur instanceof String) {
                out.add((String) cur);
                continue;
            }
            if (cur instanceof Collection) {
                for (Object o : (Collection<?>) cur) stack.push(o);
                continue;
            }
            if (cur.getClass().isArray()) {
                int len = Array.getLength(cur);
                for (int i = 0; i < len; i++) stack.push(Array.get(cur, i));
                continue;
            }
            if (isPrimitiveLike(cur.getClass())) {
                // ignore numbers/booleans unless you want them in keywords
                continue;
            }

            // Try common getters: name/title/message/error/description/tags/id
            for (String m : new String[]{"getName","name","getTitle","title","getMessage","message",
                    "getError","error","getFailureMessage","failureMessage","getDescription","description",
                    "getId","id","getStatus","status","getTag","tag","getTags","tags","getScenarioName","scenarioName",
                    "getFeatureName","featureName"}) {
                try {
                    Method mm = cur.getClass().getMethod(m);
                    mm.setAccessible(true);
                    Object val = mm.invoke(cur);
                    if (val == null) continue;
                    if (val instanceof String) {
                        out.add((String) val);
                    } else if (val instanceof Collection) {
                        for (Object o : (Collection<?>) val) {
                            if (o instanceof String) out.add((String) o);
                            else stack.push(o);
                        }
                    } else {
                        stack.push(val);
                    }
                } catch (NoSuchMethodException ignore) {
                } catch (Throwable ignore) {
                }
            }

            // Also traverse all public getters that take no args and return something
            for (Method m : cur.getClass().getMethods()) {
                if (m.getParameterCount() == 0 &&
                        (m.getName().startsWith("get") || m.getName().startsWith("is"))) {
                    Class<?> rt = m.getReturnType();
                    if (rt == Void.TYPE) continue;
                    try {
                        Object val = m.invoke(cur);
                        if (val == null) continue;
                        if (val instanceof String) out.add((String) val);
                        else if (val instanceof Collection) {
                            for (Object o : (Collection<?>) val) {
                                if (o instanceof String) out.add((String) o);
                                else stack.push(o);
                            }
                        } else if (!isPrimitiveLike(rt)) {
                            stack.push(val);
                        }
                    } catch (Throwable ignore) { }
                }
            }
        }
        return out;
    }

    private static boolean isPrimitiveLike(Class<?> c) {
        return c.isPrimitive() ||
                Number.class.isAssignableFrom(c) ||
                Boolean.class.isAssignableFrom(c) ||
                Character.class.isAssignableFrom(c) ||
                Enum.class.isAssignableFrom(c);
    }
}
