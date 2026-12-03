package com.yakmeogeotgae.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 저장소의 문서를 읽는다. */
final class Documents {

    static final Pattern ADR_NUMBER = Pattern.compile("ADR-(\\d{4})");

    private static final List<String> CURRENT = List.of("AGENTS.md", "CLAUDE.md", ".claude", "docs");

    /** 병합한 spec, plan, 일지, 트러블슈팅 문서는 고치지 않는 기록이고, 워크트리는 저장소의 복사본이다. */
    private static final List<String> NOT_CURRENT = List.of(
        "docs/spec/",
        "docs/plan/",
        "docs/journal/",
        "docs/troubleshooting/",
        ".claude/worktrees/"
    );

    private final Path root;

    Documents(Path root) {
        this.root = root;
    }

    /** 지금의 사실을 적는 문서다. 기록으로 남기는 문서와 대체된 ADR은 뺀다. */
    List<Document> current() {
        return CURRENT.stream()
            .map(root::resolve)
            .filter(Files::exists)
            .flatMap(this::markdownFiles)
            .filter(file -> NOT_CURRENT.stream().noneMatch(folder -> relative(file).startsWith(folder)))
            .sorted()
            .map(this::read)
            .filter(document -> !document.isReplacedAdr())
            .toList();
    }

    /** 상태를 적어야 하는 아키텍처, 도메인 문서, ADR이다. 대체된 ADR도 들어 있다. */
    List<Document> withStatus() {
        return Stream.of("docs/architecture.md", "docs/domain", "docs/adr")
            .map(root::resolve)
            .filter(Files::exists)
            .flatMap(this::markdownFiles)
            .sorted()
            .map(this::read)
            .toList();
    }

    /** ADR을 번호(네 자리)로 찾는다. */
    Map<String, Document> adrs() {
        Path folder = root.resolve("docs/adr");

        if (!Files.isDirectory(folder)) {
            return Map.of();
        }

        try (Stream<Path> paths = Files.list(folder)) {
            return paths
                .filter(path -> path.getFileName().toString().matches("\\d{4}-.*\\.md"))
                .collect(Collectors.toMap(path -> path.getFileName().toString().substring(0, 4), this::read));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Document read(Path file) {
        try {
            return new Document(relative(file), Files.readAllLines(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Stream<Path> markdownFiles(Path start) {
        try (Stream<Path> paths = Files.walk(start)) {
            return paths.filter(path -> path.toString().endsWith(".md"))
                .toList()
                .stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String relative(Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    record Document(
        String path,
        List<String> lines
    ) {

        private static final String STATUS_LABEL = "- 상태: ";
        private static final String REPLACES_LABEL = "- 대체:";
        private static final Pattern REPLACED_STATUS = Pattern.compile("대체됨 \\(ADR-\\d{4}\\)");

        boolean isAdr() {
            return path.startsWith("docs/adr/");
        }

        String status() {
            return textAfter(STATUS_LABEL).orElse("없음");
        }

        /** 초안과 승인은 모든 문서의 상태이고, 대체됨은 ADR만의 상태다. */
        boolean hasAllowedStatus() {
            return status().equals("초안") || isApproved() || isAdr() && REPLACED_STATUS.matcher(status()).matches();
        }

        boolean isApproved() {
            return status().equals("승인");
        }

        /** 대체된 ADR은 지난 결정의 기록이다. */
        boolean isReplacedAdr() {
            return isAdr() && status().startsWith("대체됨");
        }

        boolean isReplacedBy(String number) {
            return status().equals("대체됨 (ADR-" + number + ")");
        }

        boolean replaces(String number) {
            return replacedNumbers().contains(number);
        }

        /** 이 ADR이 `대체:`에 적은 ADR의 번호다. */
        List<String> replacedNumbers() {
            return adrNumbers(textAfter(REPLACES_LABEL).orElse(""));
        }

        /** 대체된 ADR의 상태가 가리키는 새 ADR의 번호다. */
        List<String> successorNumbers() {
            return isReplacedAdr() ? adrNumbers(status()) : List.of();
        }

        private Optional<String> textAfter(String label) {
            return lines.stream()
                .filter(line -> line.startsWith(label))
                .map(line -> line.substring(label.length()).strip())
                .findFirst();
        }

        private static List<String> adrNumbers(String text) {
            return ADR_NUMBER.matcher(text)
                .results()
                .map(result -> result.group(1))
                .toList();
        }

    }

}
