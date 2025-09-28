package com.atomiq.exec.report;

import com.atomiq.exec.model.ReportModel;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import com.github.jknack.handlebars.Context;
import com.github.jknack.handlebars.helper.StringHelpers;
import com.github.jknack.handlebars.helper.ConditionalHelpers;
import com.github.jknack.handlebars.context.FieldValueResolver;
import com.github.jknack.handlebars.context.JavaBeanValueResolver;
import com.github.jknack.handlebars.context.MapValueResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/**
 * Generates the Executive HTML report from a ReportModel.
 * Fix: use explicit value resolvers so Handlebars can read public fields.
 * Also writes a debug JSON snapshot of the model to target/exec-report-model.json.
 */
public class ReportGenerator {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static String render(ReportModel model) throws IOException {
        Handlebars hb = new Handlebars();

        // Optional but useful built-in helpers
        hb.registerHelpers(StringHelpers.class);
        hb.registerHelpers(ConditionalHelpers.class);

        // Load the template (use classpath loading when you package as a JAR)
        String tpl = Files.readString(
                Path.of("src/main/resources/templates/executive.hbs"),
                StandardCharsets.UTF_8
        );

        Template t = hb.compileInline(tpl);

        // DEBUG: write the exact model the template will receive
        Path debug = Path.of("target/exec-report-model.json");
        try {
            Files.createDirectories(debug.getParent());
            Files.writeString(debug, GSON.toJson(model), StandardCharsets.UTF_8);
        } catch (Exception ignore) { }

        // IMPORTANT: supply resolvers so {{field}} and {{#each list}} work with public fields
        Context ctx = Context.newBuilder(model)
                .resolver(
                        MapValueResolver.INSTANCE,
                        JavaBeanValueResolver.INSTANCE,
                        FieldValueResolver.INSTANCE
                )
                .build();

        return t.apply(ctx);
    }
}
