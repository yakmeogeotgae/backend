package com.yakmeogeotgae.architecture;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/** {@code .claude/rules/conventions.md}의 규칙 가운데 클래스 파일에 남지 않아 소스로 판정하는 것. 위반은 {@code 경로:줄: 그 줄의 코드}로 돌려준다. */
final class SourceRules {

    private static final String TEST_ROOT = "src/test/";
    private static final Pattern VAR_DECLARATION = Pattern.compile("var\\s+\\p{javaJavaIdentifierStart}");

    private static final Set<String> BUILDER_METHODS = Set.of("builder", "newBuilder");
    private static final Pattern FIXTURE_CLASS = Pattern.compile("\\p{javaUpperCase}\\w*Fixture|Fixture");

    private SourceRules() {
    }

    /** 폴더 아래의 모든 Java 소스를 읽는다. 하나도 없으면 폴더가 틀린 것이라 실패한다. */
    static List<Source> read(Path root) {
        try (Stream<Path> files = Files.walk(root)) {
            List<Source> sources = files.filter(file -> file.toString().endsWith(".java"))
                .map(SourceRules::sourceOf)
                .toList();

            if (sources.isEmpty()) {
                throw new IllegalStateException("no Java sources under " + root);
            }

            return sources;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<String> varUses(List<Source> sources) {
        List<Source> outsideTests = sources.stream()
            .filter(source -> !source.path().startsWith(TEST_ROOT))
            .toList();

        return scan(outsideTests, VarScanner::new);
    }

    /** 값을 넣는 빌더나 Fixture의 체이닝에서 호출 둘이 한 줄에 있는 곳. 체이닝마다 하나만 돌려준다. */
    static List<String> unbrokenChains(List<Source> sources) {
        return scan(sources, ChainScanner::new);
    }

    private static Source sourceOf(Path file) {
        try {
            return new Source(file.toString().replace(File.separatorChar, '/'), Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> scan(List<Source> sources, ScannerFactory factory) {
        if (sources.isEmpty()) {
            return List.of();
        }

        Map<URI, Source> byUri = sources.stream()
            .collect(Collectors.toMap(SourceFile::uriOf, Function.identity()));
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavacTask task = (JavacTask) ToolProvider.getSystemJavaCompiler()
            .getTask(
                null,
                null,
                diagnostics,
                List.of("-proc:none"),
                null,
                sources.stream().map(SourceFile::new).toList()
            );
        SourcePositions positions = Trees.instance(task).getSourcePositions();
        List<String> violations = new ArrayList<>();

        for (CompilationUnitTree unit : parse(task)) {
            // 컴파일러가 파일 객체를 감싸서 돌려주므로 URI로 원래의 소스를 찾는다.
            Source source = byUri.get(unit.getSourceFile().toUri());

            factory.create(new Parsed(source, unit, positions, violations)).scan(unit, null);
        }
        // 읽지 못한 소스를 위반이 없는 것으로 넘기지 않는다.
        if (diagnostics.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR)) {
            throw new IllegalStateException("cannot parse the sources: " + diagnostics.getDiagnostics());
        }

        return violations;
    }

    private static Iterable<? extends CompilationUnitTree> parse(JavacTask task) {
        try {
            return task.parse();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 경로는 저장소의 루트에서 시작한다. */
    record Source(
        String path,
        String code
    ) {

    }

    private record Parsed(
        Source source,
        CompilationUnitTree unit,
        SourcePositions positions,
        List<String> violations
    ) {

        long lineOf(long position) {
            return unit.getLineMap().getLineNumber(position);
        }

        long endOf(Tree tree) {
            return positions.getEndPosition(unit, tree);
        }

        void report(long position) {
            int line = (int) lineOf(position);

            violations.add(source.path() + ":" + line + ": " + source.code().lines().toList().get(line - 1).strip());
        }

    }

    private interface ScannerFactory {

        TreeScanner<Void, Void> create(Parsed parsed);

    }

    private static final class VarScanner extends TreeScanner<Void, Void> {

        private final Parsed parsed;

        private VarScanner(Parsed parsed) {
            this.parsed = parsed;
        }

        @Override
        public Void visitVariable(VariableTree node, Void unused) {
            long start = startOfType(node);
            long end = parsed.endOf(node);

            if (start >= 0 && end > start) {
                String declaration = parsed.source().code().substring((int) start, (int) end).stripLeading();

                if (VAR_DECLARATION.matcher(declaration).lookingAt()) {
                    parsed.report(start);
                }
            }

            return super.visitVariable(node, unused);
        }

        /** 애너테이션과 {@code final}의 뒤다. 없으면 선언의 시작이다. */
        private long startOfType(VariableTree node) {
            long afterModifiers = parsed.endOf(node.getModifiers());

            return afterModifiers >= 0
                ? afterModifiers
                : parsed.positions().getStartPosition(parsed.unit(), node);
        }

    }

    /**
     * 파서만 쓰므로 타입은 모른다. 빌더의 체이닝은 {@code builder}, {@code newBuilder}라는 이름으로, Fixture의 체이닝은 이름이 {@code Fixture}로 끝나는 클래스의
     * 호출과 정적 import로 가린다.
     */
    private static final class ChainScanner extends TreeScanner<Void, Void> {

        private final Parsed parsed;
        private final Set<MethodInvocationTree> receivers = new HashSet<>();
        private final Set<String> importedFixtureMethods = new HashSet<>();

        private ChainScanner(Parsed parsed) {
            this.parsed = parsed;
        }

        @Override
        public Void visitImport(ImportTree node, Void unused) {
            if (node.isStatic() && node.getQualifiedIdentifier() instanceof MemberSelectTree member
                && isFixtureClass(member.getExpression())) {
                importedFixtureMethods.add(member.getIdentifier().toString());
            }

            return super.visitImport(node, unused);
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
            if (!receivers.contains(node)) {
                check(chainEndingWith(node));
            }

            return super.visitMethodInvocation(node, unused);
        }

        /** 앞에서 부른 것부터 담는다. 체이닝의 앞쪽 호출은 따로 검사하지 않는다. */
        private List<MethodInvocationTree> chainEndingWith(MethodInvocationTree last) {
            List<MethodInvocationTree> chain = new ArrayList<>();
            ExpressionTree current = last;

            while (current instanceof MethodInvocationTree call) {
                chain.addFirst(call);
                receivers.add(call);
                current = call.getMethodSelect() instanceof MemberSelectTree select ? select.getExpression() : null;
            }

            return chain;
        }

        private void check(List<MethodInvocationTree> chain) {
            int start = IntStream.range(0, chain.size())
                .filter(i -> startsBuilderOrFixture(chain.get(i)))
                .findFirst()
                .orElse(chain.size());
            List<MethodInvocationTree> calls = chain.subList(Math.min(start + 1, chain.size()), chain.size());

            if (calls.stream().allMatch(call -> call.getArguments().isEmpty())) {
                return;
            }

            MethodInvocationTree previous = chain.get(start);

            for (MethodInvocationTree call : calls) {
                long name = startOfName((MemberSelectTree) call.getMethodSelect());

                if (parsed.lineOf(name) == parsed.lineOf(parsed.endOf(previous))) {
                    parsed.report(name);
                    return;
                }

                previous = call;
            }
        }

        private boolean startsBuilderOrFixture(MethodInvocationTree call) {
            if (call.getMethodSelect() instanceof MemberSelectTree select) {
                return BUILDER_METHODS.contains(select.getIdentifier().toString())
                    || isFixtureClass(select.getExpression());
            }

            String name = call.getMethodSelect().toString();

            return BUILDER_METHODS.contains(name) || importedFixtureMethods.contains(name);
        }

        private boolean isFixtureClass(ExpressionTree expression) {
            String name = switch (expression) {
                case IdentifierTree identifier -> identifier.getName().toString();
                case MemberSelectTree select -> select.getIdentifier().toString();
                default -> "";
            };

            return FIXTURE_CLASS.matcher(name).matches();
        }

        private long startOfName(MemberSelectTree select) {
            return parsed.endOf(select) - select.getIdentifier().length();
        }

    }

    private static final class SourceFile extends SimpleJavaFileObject {

        private final Source source;

        private SourceFile(Source source) {
            super(uriOf(source), Kind.SOURCE);
            this.source = source;
        }

        private static URI uriOf(Source source) {
            return URI.create("string:///" + source.path());
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return source.code();
        }

    }

}
