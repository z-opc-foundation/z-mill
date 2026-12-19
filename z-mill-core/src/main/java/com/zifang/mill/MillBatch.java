package com.zifang.mill;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/** 批量研磨：目录进、成品出。逐文件隔离失败，输出目录镜像相对路径，产出汇总报告。 */
public final class MillBatch {

    /** 一次批量研磨的台账。details 一行一个文件：ok / unsupported / failed 前缀。 */
    public record Report(int total, int ok, int unsupported, int failed, List<String> details) {
    }

    /** 并行度上限：IO 与解析混合负载，跟 CPU 核数挂钩但封顶 8，避免打开上百个文件句柄。 */
    static final int MAX_PARALLELISM = 8;

    private MillBatch() {
    }

    public static Report grindAll(Mill mill, Path inputDir, Path outDir, List<MillView> views) throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(inputDir)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().startsWith("."))
                    .forEach(files::add);
        }
        files.sort(Comparator.comparing(p -> p.getFileName().toString()));

        int workers = Math.min(MAX_PARALLELISM, Math.max(1, Runtime.getRuntime().availableProcessors()));
        FileOutcome[] outcomes = new FileOutcome[files.size()];
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(workers, Math.max(1, files.size())));
        try {
            List<Future<FileOutcome>> futures = new ArrayList<>(files.size());
            for (Path file : files) {
                futures.add(pool.submit(() -> grindOne(mill, inputDir, outDir, file, views)));
            }
            for (int i = 0; i < files.size(); i++) {
                try {
                    outcomes[i] = futures.get(i).get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("批量研磨被中断", e);
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof RuntimeException re) {
                        throw re;
                    }
                    if (cause instanceof Error err) {
                        throw err;
                    }
                    throw new IOException(cause);
                }
            }
        } finally {
            pool.shutdownNow();
        }

        int ok = 0;
        int unsupported = 0;
        int failed = 0;
        List<String> details = new ArrayList<>(files.size());
        // 台账按文件顺序回放，并行执行不改变报告确定性。
        for (FileOutcome outcome : outcomes) {
            switch (outcome.status) {
                case OK -> ok++;
                case UNSUPPORTED -> unsupported++;
                case FAILED -> failed++;
            }
            details.add(outcome.detail);
        }
        return new Report(files.size(), ok, unsupported, failed, List.copyOf(details));
    }

    private enum Status { OK, UNSUPPORTED, FAILED }

    private record FileOutcome(Status status, String detail) {
    }

    private static FileOutcome grindOne(Mill mill, Path inputDir, Path outDir, Path file, List<MillView> views) {
        Path relative = inputDir.relativize(file).normalize();
        Path target = outDir.resolve(relative);
        String name = file.getFileName().toString();
        String base = stripExtension(name);
        try {
            byte[] data = Files.readAllBytes(file);
            if (!mill.supports(data)) {
                return new FileOutcome(Status.UNSUPPORTED, "unsupported " + relative);
            }
            MillOutput output = mill.grind(data, name);
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            for (MillView view : views) {
                Files.writeString(target.resolveSibling(base + "." + view.extension()),
                        view.render(output));
            }
            return new FileOutcome(Status.OK, "ok          " + relative);
        } catch (IOException | RuntimeException e) {
            return new FileOutcome(Status.FAILED,
                    "failed      " + relative + ": " + e.getMessage());
        }
    }

    /** 去掉最后一个扩展名；无扩展名原样返回。 */
    public static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name : name.substring(0, dot);
    }
}
