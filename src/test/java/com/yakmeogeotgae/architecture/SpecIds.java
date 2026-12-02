package com.yakmeogeotgae.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** spec의 수용 기준 번호와 도메인 문서의 규칙 ID를 문서에서 읽는다. 표의 첫 칸에 적힌 번호만 정의로 본다. */
final class SpecIds {

    private static final Pattern CRITERION_ROW = Pattern.compile("^\\| (AC-\\d+) \\|", Pattern.MULTILINE);
    private static final Pattern RULE_ROW = Pattern.compile("^\\| (R-[A-Z]+-\\d+) \\|", Pattern.MULTILINE);

    private final Path specDir;
    private final Path domainDir;

    SpecIds(Path specDir, Path domainDir) {
        this.specDir = specDir;
        this.domainDir = domainDir;
    }

    /** 티켓의 spec 파일({@code 번호-*.md})이 있는지 본다. */
    boolean hasSpec(String ticket) {
        return !specFiles(ticket).isEmpty();
    }

    boolean hasCriterion(String ticket, String criterion) {
        return specFiles(ticket).stream()
            .anyMatch(file -> definedIds(file, CRITERION_ROW).contains(criterion));
    }

    boolean hasRule(String rule) {
        return files(domainDir, null).stream()
            .anyMatch(file -> definedIds(file, RULE_ROW).contains(rule));
    }

    private List<Path> specFiles(String ticket) {
        return files(specDir, ticket + "-");
    }

    private static List<Path> files(Path dir, String prefix) {
        try (Stream<Path> paths = Files.list(dir)) {
            return paths
                .filter(path -> path.getFileName().toString().endsWith(".md"))
                .filter(path -> prefix == null || path.getFileName().toString().startsWith(prefix))
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Set<String> definedIds(Path file, Pattern row) {
        try {
            Matcher matcher = row.matcher(Files.readString(file));
            Set<String> ids = new HashSet<>();

            while (matcher.find()) {
                ids.add(matcher.group(1));
            }

            return ids;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
