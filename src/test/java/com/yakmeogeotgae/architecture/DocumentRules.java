package com.yakmeogeotgae.architecture;

import com.yakmeogeotgae.architecture.Documents.Document;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 문서가 가리키는 말이 깨지지 않았는지 검사한다. 어긋남마다 문서, 줄, 내용을 담은 문장을 돌려준다. */
final class DocumentRules {

    private static final Pattern REPOSITORY_PATH = Pattern.compile("`((?:docs|\\.claude|\\.github|src|config)/[^`]*)`");
    private static final Pattern PLACEHOLDER = Pattern.compile("[{<*…\\s\\p{IsHangul}]|YYYY");
    private static final Pattern LINE_NUMBER = Pattern.compile(":\\d+(-\\d+)?$");

    private static final Pattern LINK = Pattern.compile("\\]\\(([^)\\s#:]+\\.md)(?:#[^)]*)?\\)");

    private static final Pattern SECTION_REFERENCE = Pattern.compile("`([^`]+\\.md)`의 \"([^\"]+)\"");
    private static final Pattern HEADING = Pattern.compile("^#+\\s+(.+?)(?:\\s*\\([^)]*\\))?\\s*$");
    private static final Pattern ITEM = Pattern.compile("^- ([^:]+):");

    private static final Pattern RULE_ID = Pattern.compile("R-[A-Z]+-\\d+");

    /** 문서가 없는 것을 알면서 적는 경로다. 병렬 개발일 때만 생기는 폴더, 쓰지 말라고 적은 폴더, 브랜치 이름이다. */
    private static final Set<String> ABSENT_ON_PURPOSE = Set.of("docs/api/", ".claude/worktrees/", "docs/prepare");

    private final Path root;
    private final Documents documents;
    private final SpecIds specIds;
    private final Map<String, Document> adrs;
    private final List<String> violations = new ArrayList<>();

    private DocumentRules(Path root) {
        this.root = root;
        this.documents = new Documents(root);
        this.specIds = new SpecIds(root.resolve("docs/spec"), root.resolve("docs/domain"));
        this.adrs = documents.adrs();
    }

    static List<String> violations(Path root) {
        DocumentRules rules = new DocumentRules(root);
        rules.documents.current().forEach(rules::check);
        rules.documents.withStatus().forEach(rules::checkStatus);
        rules.adrs.forEach(rules::checkReplacement);

        return rules.violations;
    }

    /** 승인한 ADR의 `대체:`와 대체된 ADR의 상태는 서로를 가리켜야 한다. */
    private void checkReplacement(String number, Document adr) {
        if (adr.isApproved()) {
            adr.replacedNumbers()
                .stream()
                .filter(old -> !isMarkedReplaced(old, number))
                .forEach(old -> violations.add(adr.path() + " 대체한 ADR-" + old + "의 상태가 대체됨 (ADR-" + number + ")이 아니다"));
        }

        adr.successorNumbers()
            .stream()
            .filter(successor -> !isListedAsSuccessor(successor, number))
            .forEach(successor -> violations.add(adr.path() + " ADR-" + successor + "의 대체에 ADR-" + number + "이 없다"));
    }

    private boolean isMarkedReplaced(String old, String successor) {
        return Optional.ofNullable(adrs.get(old))
            .filter(adr -> adr.isReplacedBy(successor))
            .isPresent();
    }

    private boolean isListedAsSuccessor(String successor, String old) {
        return Optional.ofNullable(adrs.get(successor))
            .filter(adr -> adr.replaces(old))
            .isPresent();
    }

    private void checkStatus(Document document) {
        if (!document.hasAllowedStatus()) {
            violations.add(document.path() + " 허용하지 않는 상태: " + document.status());
        }
    }

    private void check(Document document) {
        for (int index = 0; index < document.lines().size(); index++) {
            String location = document.path() + ":" + (index + 1);
            String line = document.lines().get(index);

            checkPaths(location, line);
            checkLinks(document, location, line);
            checkSections(location, line);
            checkRuleIds(location, line);
            checkAdrNumbers(document, location, line);
        }
    }

    private void checkAdrNumbers(Document document, String location, String line) {
        Matcher matcher = Documents.ADR_NUMBER.matcher(line);

        while (matcher.find()) {
            Document adr = adrs.get(matcher.group(1));

            if (adr == null) {
                violations.add(location + " 없는 ADR: " + matcher.group());
            } else if (adr.isReplacedAdr() && !document.isAdr()) {
                violations.add(location + " 대체된 ADR: " + matcher.group());
            }
        }
    }

    private void checkRuleIds(String location, String line) {
        Matcher matcher = RULE_ID.matcher(line);

        while (matcher.find()) {
            if (!specIds.hasRule(matcher.group())) {
                violations.add(location + " 없는 규칙 번호: " + matcher.group());
            }
        }
    }

    private void checkSections(String location, String line) {
        Matcher matcher = SECTION_REFERENCE.matcher(line);

        while (matcher.find()) {
            String path = matcher.group(1);
            String name = matcher.group(2);

            if (!hasSection(path, name)) {
                violations.add(location + " 없는 절: " + path + "의 " + name);
            }
        }
    }

    private boolean hasSection(String path, String name) {
        Path file = root.resolve(path);

        return Files.exists(file) && documents.read(file)
            .lines()
            .stream()
            .anyMatch(line -> names(HEADING, line, name) || names(ITEM, line, name));
    }

    private static boolean names(Pattern section, String line, String name) {
        Matcher matcher = section.matcher(line);

        return matcher.find() && matcher.group(1).equals(name);
    }

    private void checkLinks(Document document, String location, String line) {
        Matcher matcher = LINK.matcher(line);

        while (matcher.find()) {
            String target = matcher.group(1);

            if (!Files.exists(root.resolve(document.path()).resolveSibling(target))) {
                violations.add(location + " 없는 링크 대상: " + target);
            }
        }
    }

    private void checkPaths(String location, String line) {
        Matcher matcher = REPOSITORY_PATH.matcher(line);

        while (matcher.find()) {
            String path = LINE_NUMBER.matcher(matcher.group(1)).replaceFirst("");

            if (isReal(path) && !Files.exists(root.resolve(path))) {
                violations.add(location + " 없는 경로: " + path);
            }
        }
    }

    private static boolean isReal(String path) {
        return !PLACEHOLDER.matcher(path).find() && !ABSENT_ON_PURPOSE.contains(path);
    }

}
