
package com.atomiq.exec.model;

import java.util.*;
import java.util.stream.Collectors;

public class Aggregates {
    public static class ComponentStats {
        public String component;
        public int scenarios;
        public int failed;
        public double failureRate;
        public double avgStepDurationMs;
        public Map<String, Long> rootCauseCounts = new LinkedHashMap<>();
    }
    public List<ComponentStats> components = new ArrayList<>();
    public int totalScenarios;
    public int totalFailed;
    public double overallFailureRate;

    public static Aggregates fromProject(CucumberProject p){
        Aggregates a = new Aggregates();
        Map<String, List<CucumberProject.Scenario>> byComp = new LinkedHashMap<>();

        for (CucumberProject.Feature f : p.features){
            String comp = f.component();
            for (CucumberProject.Scenario s : f.scenarios){
                byComp.computeIfAbsent(comp, k -> new ArrayList<>()).add(s);
            }
        }

        for (Map.Entry<String,List<CucumberProject.Scenario>> e : byComp.entrySet()){
            ComponentStats cs = new ComponentStats();
            cs.component = e.getKey();
            cs.scenarios = e.getValue().size();
            cs.failed = (int) e.getValue().stream().filter(CucumberProject.Scenario::isFailed).count();
            cs.failureRate = cs.scenarios == 0 ? 0
                    : Math.round((cs.failed * 100.0 / cs.scenarios) * 100.0) / 100.0;

            long totalDur = 0L; long steps = 0L;
            Map<String, Long> rc = new LinkedHashMap<>();
            for (CucumberProject.Scenario s : e.getValue()){
                for (CucumberProject.Step st: s.steps){
                    totalDur += st.duration;
                    steps++;
                }
                s.rootCause().ifPresent(r -> rc.put(r, rc.getOrDefault(r,0L)+1));
            }
            cs.avgStepDurationMs = steps == 0 ? 0.0 : (totalDur / (double) steps) / 1000.0;
            cs.rootCauseCounts = rc.entrySet().stream()
                    .sorted((x,y)-> Long.compare(y.getValue(), x.getValue()))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                            (x,y)->x, LinkedHashMap::new));
            a.components.add(cs);
        }

        a.totalScenarios = byComp.values().stream().mapToInt(List::size).sum();
        a.totalFailed = byComp.values().stream().mapToInt(list -> (int) list.stream().filter(CucumberProject.Scenario::isFailed).count()).sum();
        a.overallFailureRate = a.totalScenarios == 0 ? 0
                : Math.round((a.totalFailed * 100.0 / a.totalScenarios) * 100.0) / 100.0;

        // sort by failure rate desc then scenarios desc
        a.components.sort(Comparator.<ComponentStats>comparingDouble(c -> -c.failureRate).thenComparingInt(c -> -c.scenarios));
        return a;
    }
}
