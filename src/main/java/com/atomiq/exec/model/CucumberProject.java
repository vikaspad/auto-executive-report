
package com.atomiq.exec.model;

import java.util.*;
import java.util.stream.Collectors;

/** In-memory view of a Cucumber JSON report (features -> scenarios -> steps). */
public class CucumberProject {
    public final List<Feature> features = new ArrayList<>();

    public static class Feature {
        public String name;
        public String uri;
        public List<String> tags = new ArrayList<>();
        public final List<Scenario> scenarios = new ArrayList<>();

        public String component(){
            // Prefer top-level tags like @payments; else use feature name
            for (String t: tags){
                if (t.startsWith("@")) return t.substring(1);
            }
            return name;
        }
    }

    public static class Scenario {
        public String name;
        public List<String> tags = new ArrayList<>();
        public final List<Step> steps = new ArrayList<>();

        public boolean isFailed(){
            return steps.stream().anyMatch(s -> "failed".equalsIgnoreCase(s.status));
        }
        public Optional<String> rootCause(){
            return tags.stream().filter(t -> t.startsWith("@rootCause:"))
                    .map(t -> t.substring("@rootCause:".length())).findFirst();
        }
    }

    public static class Step {
        public String name;
        public String status;
        public long duration; // microseconds-like units from sample
        public String errorMessage;
    }

    @SuppressWarnings("unchecked")
    public static CucumberProject fromRaw(List<Map<String,Object>> raw){
        CucumberProject p = new CucumberProject();
        for (Map<String,Object> f : raw){
            Feature feat = new Feature();
            feat.name = String.valueOf(f.getOrDefault("name", "Unnamed Feature"));
            feat.uri = String.valueOf(f.getOrDefault("uri", ""));

            List<Map<String,Object>> fTags = (List<Map<String,Object>>) f.getOrDefault("tags", Collections.emptyList());
            for (Map<String,Object> t: fTags){
                Object n = t.get("name");
                if (n!=null) feat.tags.add(String.valueOf(n));
            }

            List<Map<String,Object>> elements = (List<Map<String,Object>>) f.getOrDefault("elements", Collections.emptyList());
            for (Map<String,Object> e: elements){
                Scenario sc = new Scenario();
                sc.name = String.valueOf(e.getOrDefault("name","Unnamed Scenario"));
                List<Map<String,Object>> sTags = (List<Map<String,Object>>) e.getOrDefault("tags", Collections.emptyList());
                for (Map<String,Object> t: sTags){
                    Object n = t.get("name");
                    if (n!=null) sc.tags.add(String.valueOf(n));
                }
                List<Map<String,Object>> steps = (List<Map<String,Object>>) e.getOrDefault("steps", Collections.emptyList());
                for (Map<String,Object> st: steps){
                    Step step = new Step();
                    step.name = String.valueOf(st.getOrDefault("name",""));
                    Map<String,Object> result = (Map<String,Object>) st.getOrDefault("result", Collections.emptyMap());
                    step.status = String.valueOf(result.getOrDefault("status","unknown"));
                    Object dur = result.get("duration");
                    if (dur instanceof Number) step.duration = ((Number) dur).longValue();
                    else step.duration = 0L;
                    Object err = result.get("error_message");
                    if (err != null) step.errorMessage = String.valueOf(err);
                    sc.steps.add(step);
                }
                feat.scenarios.add(sc);
            }
            p.features.add(feat);
        }
        return p;
    }
}
