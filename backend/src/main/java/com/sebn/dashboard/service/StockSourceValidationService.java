package com.sebn.dashboard.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validates coherence between file name and requested source.
 *
 * <p>This service does NOT authorize sources as REAL - it only detects
 * inconsistencies between file naming patterns and requested sources.
 * The actual classification (REAL vs UNKNOWN vs SYNTHETIC) is handled
 * by RuleEngine based on verification mechanisms not yet implemented.
 */
@Service
@RequiredArgsConstructor
public class StockSourceValidationService {

    @Value("${stock.import.coherence.patterns:}")
    private String coherencePatternsConfig;

    @Value("${stock.import.default.source:FILE_IMPORT_UNVERIFIED}")
    private String defaultSource;

    private List<PatternRule> parsedRules;

    /**
     * Validates the requested source against the file name and returns any coherence warning.
     *
     * @param fileName The name of the file being imported
     * @param requestedSource The source requested by the user (may be null)
     * @return ValidationResult containing the effective source and any coherence warning
     */
    public ValidationResult validate(String fileName, String requestedSource) {
        if (parsedRules == null) {
            parseConfiguration();
        }

        String effectiveSource = (requestedSource != null && !requestedSource.isEmpty())
                ? requestedSource
                : defaultSource;

        String coherenceWarning = checkCoherence(fileName, effectiveSource);

        return new ValidationResult(effectiveSource, coherenceWarning);
    }

    /**
     * Returns the default source configured in application.properties.
     */
    public String getDefaultSource() {
        return defaultSource;
    }

    private String checkCoherence(String fileName, String source) {
        if (fileName == null || fileName.isEmpty()) {
            return null;
        }

        for (PatternRule rule : parsedRules) {
            if (rule.pattern.matcher(fileName).matches()) {
                if (!rule.allowedSources.contains(source)) {
                    return String.format(
                            "Nom de fichier '%s' cohérent avec une source vérifiée, mais source '%s' demandée. " +
                            "Cette incohérence doit être vérifiée.",
                            fileName,
                            source);
                }
                // Pattern matches and source is in allowed list - no warning
                return null;
            }
        }

        // No pattern matched - no constraint
        return null;
    }

    private void parseConfiguration() {
        parsedRules = new ArrayList<>();

        if (coherencePatternsConfig == null || coherencePatternsConfig.isEmpty()) {
            return;
        }

        String[] ruleStrings = coherencePatternsConfig.split(";");
        for (String ruleString : ruleStrings) {
            String[] parts = ruleString.split("=");
            if (parts.length != 2) {
                continue;
            }

            String patternStr = parts[0].trim();
            String sourcesStr = parts[1].trim();

            try {
                Pattern pattern = Pattern.compile(patternStr.replace("*", ".*"));
                List<String> allowedSources = List.of(sourcesStr.split(","));
                parsedRules.add(new PatternRule(pattern, allowedSources));
            } catch (Exception e) {
                // Invalid pattern - skip this rule
            }
        }
    }

    @Getter
    private static class PatternRule {
        private final Pattern pattern;
        private final List<String> allowedSources;

        PatternRule(Pattern pattern, List<String> allowedSources) {
            this.pattern = pattern;
            this.allowedSources = allowedSources;
        }
    }

    @Getter
    public static class ValidationResult {
        private final String effectiveSource;
        private final String coherenceWarning;

        ValidationResult(String effectiveSource, String coherenceWarning) {
            this.effectiveSource = effectiveSource;
            this.coherenceWarning = coherenceWarning;
        }
    }
}
