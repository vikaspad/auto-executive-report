
package com.atomiq.exec.model;

import com.atomiq.exec.nlp.NlpAnalyzer;

import java.util.*;
import java.util.stream.Collectors;

public class ReportModel {
    public String generatedAt;
    public int totalScenarios;
    public int totalFailed;
    public double overallFailureRate;
    public List<SectionCoverage> coverage = new ArrayList<>();
    public List<SectionDefectDensity> defectDensity = new ArrayList<>();
    public List<SectionConcern> areasOfConcern = new ArrayList<>();
    public List<SectionRootCause> rootCausePerComponent = new ArrayList<>();
    public List<SectionImprovement> improvements = new ArrayList<>();
    public List<String> keywords = new ArrayList<>();

    public static class SectionCoverage {
        public String component;
        public int scenarios;
        public double percentOfTotal;
    }
    public static class SectionDefectDensity {
        public String component;
        public int failed;
        public double failureRate;
    }
    public static class SectionConcern {
        public String component;
        public String rationale;
    }
    public static class SectionRootCause {
        public String component;
        public List<Map.Entry<String, Long>> rootCauses;
    }
    public static class SectionImprovement {
        public String component;
        public List<String> recommendations;
    }

    public static ReportModel from(Aggregates aggs, NlpAnalyzer.Analysis nlp){
        ReportModel m = new ReportModel();
        m.generatedAt = new Date().toString();
        m.totalScenarios = aggs.totalScenarios;
        m.totalFailed = aggs.totalFailed;
        m.overallFailureRate = aggs.overallFailureRate;

        for (Aggregates.ComponentStats cs : aggs.components){
            SectionCoverage cov = new SectionCoverage();
            cov.component = cs.component;
            cov.scenarios = cs.scenarios;
            cov.percentOfTotal = aggs.totalScenarios == 0 ? 0
                    : Math.round((100.0 * cs.scenarios / aggs.totalScenarios) * 100.0) / 100.0;
            m.coverage.add(cov);

            SectionDefectDensity dd = new SectionDefectDensity();
            dd.component = cs.component;
            dd.failed = cs.failed;
            dd.failureRate = cs.failureRate;
            m.defectDensity.add(dd);

            if (cs.failureRate > 0.3 || cs.avgStepDurationMs > 800){
                SectionConcern c = new SectionConcern();
                c.component = cs.component;
                c.rationale = String.format("High failure rate (%.0f%%) and/or slow avg step time (%.0f ms)",
                        cs.failureRate, cs.avgStepDurationMs);
                m.areasOfConcern.add(c);
            }

            SectionRootCause rc = new SectionRootCause();
            rc.component = cs.component;
            rc.rootCauses = new ArrayList<>(cs.rootCauseCounts.entrySet());
            m.rootCausePerComponent.add(rc);

            SectionImprovement imp = new SectionImprovement();
            imp.component = cs.component;
            imp.recommendations = heuristics(cs);
            m.improvements.add(imp);
        }

        m.keywords = nlp.keywords;
        return m;
    }

    static List<String> heuristics(Aggregates.ComponentStats cs){
        List<String> recs = new ArrayList<>();
        if (cs.failureRate > 0.2) recs.add("Increase negative-path test depth and add contract tests.");
        if (cs.rootCauseCounts.keySet().stream().anyMatch(k-> k.toLowerCase().contains("timeout")))
            recs.add("Introduce timeouts, retries, and observability for dependencies.");
        if (cs.rootCauseCounts.keySet().stream().anyMatch(k-> k.toLowerCase().contains("validation")))
            recs.add("Tighten input validation and add field-level tests.");
        if (cs.avgStepDurationMs > 800)
            recs.add("Profile slow steps and optimize queries or reduce external calls.");
        if (recs.isEmpty()) recs.add("Maintain coverage; add canary tests and SLIs/SLOs.");
        return recs;
    }
}
