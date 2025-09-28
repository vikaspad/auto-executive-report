# Executive Report (Spark NLP, Java)

Generates a polished HTML executive report from a `cucumber-report.json`, with NLP-powered keyword highlights.

## Build

```bash
cd executive-report-spark-nlp
mvn -q -DskipTests package
```

> If building a fat jar for local runs, Spark is marked `provided`. When launching, add Spark to the classpath via `spark-submit` **or** change the `scope` to `compile` for spark-core/sql in `pom.xml` if you prefer a standalone jar.

## Run (local)

### Option A: spark-submit (recommended)
```bash
spark-submit \
  --class com.atomiq.exec.App \
  target/executive-report-1.0.0-shaded.jar \
  --input /path/to/cucumber-report.json \
  --output ExecutiveReport.html
```

### Option B: Plain `java -jar` (requires Spark jars on classpath)
```bash
java -jar target/executive-report-1.0.0-shaded.jar \
  --input /path/to/cucumber-report.json \
  --output ExecutiveReport.html
```

### Flags
- `--skipNlp true` to bypass Spark NLP if your environment can’t download models/jars.

## What it does
- Parses Cucumber JSON (features → scenarios → steps).
- Computes coverage %, defect density, areas of concern (by failure rate / slowness), root-cause clusters, and improvement tips.
- Uses **Spark NLP LightPipeline** with **YAKE** keyword extraction to summarize common themes from failures, names, and tags.

## Input
Place your `cucumber-report.json` next to the jar or pass `--input` with its path. If you used my earlier augmented file, you can pass that path too.

## Output
Produces `ExecutiveReport.html` (fully self-contained static HTML).
