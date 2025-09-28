
package com.atomiq.exec;

import com.atomiq.exec.model.*;
import com.atomiq.exec.nlp.NlpAnalyzer;
import com.atomiq.exec.report.ReportGenerator;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.apache.commons.lang3.StringUtils;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * CLI:
 *   java -jar target/executive-report-1.0.0-shaded.jar --input path/to/cucumber.json --output ExecutiveReport.html
 */
public class App {
    public static void main(String[] args) throws Exception {
        Map<String, String> cli = parseArgs(args);
        String inPath = cli.getOrDefault("input", "cucumber-report.json");
        String outPath = cli.getOrDefault("output", "ExecutiveReport.html");
        boolean skipNlp = Boolean.parseBoolean(cli.getOrDefault("skipNlp", "false"));

        System.out.println("Input: " + inPath);
        System.out.println("Output: " + outPath);
        System.out.println("skipNlp: " + skipNlp);

        // Load Cucumber JSON
        List<Map<String, Object>> raw = loadJson(inPath);
        CucumberProject project = CucumberProject.fromRaw(raw);

        // Aggregate metrics
        Aggregates aggs = Aggregates.fromProject(project);

        // NLP: analyze failure messages + names/tags for keyphrases & sentiment
        NlpAnalyzer.Analysis nlp = skipNlp
                ? NlpAnalyzer.Analysis.empty()
                : NlpAnalyzer.analyze(project);

        // Build report model
        ReportModel model = ReportModel.from(aggs, nlp);

        // Generate HTML
        String html = ReportGenerator.render(model);
        Files.writeString(Path.of(outPath), html, StandardCharsets.UTF_8);
        System.out.println("Wrote report -> " + outPath);
    }

    static Map<String,String> parseArgs(String[] args){
        Map<String,String> m = new HashMap<>();
        for (int i=0; i<args.length; i++){
            if (args[i].startsWith("--")){
                String key = args[i].substring(2);
                String val = (i+1<args.length && !args[i+1].startsWith("--")) ? args[++i] : "true";
                m.put(key, val);
            }
        }
        return m;
    }

    static List<Map<String,Object>> loadJson(String path) throws IOException {
        String json = Files.readString(Path.of(path), StandardCharsets.UTF_8);
        Type listType = new TypeToken<List<Map<String,Object>>>(){}.getType();
        return new Gson().fromJson(json, listType);
    }
}
