package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.enums.JudgeMode;
import com.oj.ojcopilot.enums.Language;
import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.pojo.TestCase;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import com.oj.ojcopilot.repository.TestCaseRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class JudgeService {
    private static final Logger logger = LoggerFactory.getLogger(JudgeService.class);

    @Autowired
    private SubmissionRepository submissionRepository;
    @Autowired
    private ProblemRepository problemRepository;
    @Autowired
    private TestCaseRepository testCaseRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Docker 沙箱配置
    private static final String REAL_TMP = getRealTmpDir();
    private static final String SANDBOX_IMAGE = "oj-judge:latest";
    // 注：Docker模式下时间测量含容器启动/IO开销，非精确CPU时间；非Docker模式内存显示为0
    private static final boolean SANDBOX_ENABLED = checkDockerAvailable();
    /** H22: runCode 最大并发数 */
    private static final int RUN_CODE_MAX_CONCURRENT = 3;
    private final java.util.concurrent.Semaphore runCodeSemaphore = new java.util.concurrent.Semaphore(RUN_CODE_MAX_CONCURRENT, true);

    /** 获取问题内存限制（KB）。兼容旧数据：< 1000 视为 MB */
    private int getMemoryLimitKb(com.oj.ojcopilot.pojo.Problem problem) {
        int val = problem.getMemoryLimit() != null ? problem.getMemoryLimit() : 262144;
        return val < 1000 ? val * 1024 : val;
    }

    static {
        logger.info("[JudgeService] Docker sandbox: {}", SANDBOX_ENABLED ? "ENABLED" : "DISABLED");
        logger.info("[JudgeService] Temp dir: {}", REAL_TMP);
    }

    private static boolean checkDockerAvailable() {
        String[] dockerCmds = {"docker", "docker.exe"};
        for (String cmd : dockerCmds) {
            Process p = null;
            try {
                p = new ProcessBuilder(cmd, "version").start();
                if (p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0) { return true; }
            } catch (Exception e) { logger.debug("Docker command not available: {}", e.getMessage()); }
            finally {
                if (p != null) p.destroyForcibly();
            }
        }
        return false;
    }

    /** 在 Docker 沙箱中执行命令，返回进程对象。
     * 容器内部会写入内存峰值到 /judge/mem_peak.txt */
    private Process sandboxExec(String tempDir, int timeLimitMs, int memoryLimitKb,
                                 boolean readOnly, String... command) throws IOException {
        int memoryMb = Math.max(memoryLimitKb / 1024, 16);
        int timeoutSec = Math.max(timeLimitMs / 1000, 1);
        String mountMode = readOnly ? ":ro" : ":rw";
        new java.io.File(tempDir, "docker.cid").delete();
        new java.io.File(tempDir, "mem_peak.txt").delete();

        List<String> cmd = new ArrayList<>();
        cmd.add("docker"); cmd.add("run"); cmd.add("-i");
        cmd.add("--cidfile"); cmd.add(tempDir + "/docker.cid");
        cmd.add("--network=none");
        cmd.add("--memory=" + memoryMb + "m");
        cmd.add("--cpus=1");
        cmd.add("--pids-limit=100");
        cmd.add("--tmpfs"); cmd.add("/tmp:rw,noexec,nosuid,size=128M");
        cmd.add("-v"); cmd.add(tempDir + ":/judge" + mountMode);  // mountMode控制读写权限
        cmd.add(SANDBOX_IMAGE);
        cmd.add("sh"); cmd.add("-c");
        StringBuilder fullCmd = new StringBuilder("timeout ").append(timeoutSec).append("s ");
        fullCmd.append("time -v -o /judge/time.txt ");
        for (String c : command) fullCmd.append(c).append(" ");
        fullCmd.append("; RC=$?");
        cmd.add(fullCmd.toString());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("MSYS_NO_PATHCONV", "1");  // 阻止 Git Bash 转换路径
        pb.redirectErrorStream(false);
        return pb.start();
    }

    /** 读取 Docker 容器内 time -v 输出，解析耗时和内存 */
    private int collectDockerMemory(String tempDir) {
        // M18: 用轮询替代 Thread.sleep，最大等待 3 秒
        java.io.File cidFile = new java.io.File(tempDir, "docker.cid");
        for (int i = 0; i < 30; i++) {
            if (cidFile.exists()) break;
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return 0; }
        }
        if (!cidFile.exists()) return 0;
        String cid = "";
        try {
            cid = new String(java.nio.file.Files.readAllBytes(cidFile.toPath())).trim();
        } catch (Exception e) { return 0; }
        if (cid.isEmpty()) { cidFile.delete(); return 0; }

        // 直接解析 time.txt（Java 解析，不需要 awk）
        java.io.File timeFile = new java.io.File(tempDir, "time.txt");
        int memKb = 0;
        if (timeFile.exists()) {
            try {
                String content = new String(java.nio.file.Files.readAllBytes(timeFile.toPath()));
                // 提取 "Elapsed (wall clock) time (h:mm:ss or m:ss): Xm Y.Zs"
                // 提取 "Maximum resident set size (kbytes): NNNN"
                int elapsedMs = 0;
                for (String line : content.split("\n")) {
                    if (line.contains("Elapsed")) {
                        // Format: "0m 0.00s" or "0.00s"
                        String[] parts = line.substring(line.lastIndexOf(":") + 1).trim().split(" ");
                        for (String p : parts) {
                            p = p.trim();
                            if (p.endsWith("m") && !p.endsWith("0m")) elapsedMs += Integer.parseInt(p.replace("m","")) * 60000;
                            else if (p.endsWith("s")) elapsedMs += (int)(Double.parseDouble(p.replace("s","")) * 1000);
                        }
                    }
                    if (line.contains("Maximum resident")) {
                        try { memKb = Integer.parseInt(line.trim().split("\\s+")[5]); } catch(Exception e){}
                    }
                }
                if (elapsedMs > 0 || memKb > 0) {
                    try { java.nio.file.Files.writeString(new java.io.File(tempDir, "real_time_ms.txt").toPath(), String.valueOf(elapsedMs)); } catch(Exception e2){}
                }
                timeFile.delete();
            } catch (Exception e) { /* */ }
        }

        // 清理容器和 cidfile
        try { new ProcessBuilder("docker", "rm", "-f", cid).start().waitFor(2, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception e) { /* */ }
        cidFile.delete();
        return memKb;
    }

    /** 获取 Docker 沙箱内 time -v 测量的进程自身耗时（ms），无结果返回 -1 */
    private int getDockerRealTimeMs(String tempDir) {
        java.io.File f = new java.io.File(tempDir, "real_time_ms.txt");
        if (f.exists()) {
            try { int t = Integer.parseInt(new String(java.nio.file.Files.readAllBytes(f.toPath())).trim()); f.delete(); return t; }
            catch (Exception e) { /* */ }
        }
        return -1;
    }

    @org.springframework.transaction.annotation.Transactional
    public void judge(Problem problem, Submission submission) {
        // C1: Docker unavailable 时绝不回退到宿主机执行（RCE 风险）
        if (!SANDBOX_ENABLED) {
            submission.setStatus(SubmissionStatus.SYSTEM_ERROR);
            submission.setErrorInfo("判题服务不可用：Docker 沙箱未启动。");
            submissionRepository.save(submission);
            return;
        }
        Language language = submission.getLanguage();
        String code = submission.getCode();
        List<TestCase> testCases = testCaseRepository.findByProblemIdOrderBySortOrder(problem.getId());

        // 检查是否有 SPJ 测试用例，提取 spjCode（所有 SPJ 测试点共用同一个 spjCode）
        String spjCode = null;
        boolean hasSpj = testCases.stream().anyMatch(tc -> tc.getJudgeMode() == JudgeMode.SPJ);
        if (hasSpj) {
            spjCode = testCases.stream()
                    .filter(tc -> tc.getJudgeMode() == JudgeMode.SPJ && tc.getSpjCode() != null && !tc.getSpjCode().isEmpty())
                    .findFirst().map(TestCase::getSpjCode).orElse(null);
        }

        try {
            if (language == Language.JAVA) {
                judgeJava(code, testCases, submission, spjCode);
            } else if (language == Language.CPP) {
                judgeCpp(code, testCases, submission, spjCode);
            } else if (language == Language.C) {
                judgeC(code, testCases, submission, spjCode);
            } else if (language == Language.GO) {
                judgeGo(code, testCases, submission, spjCode);
            } else if (language == Language.PYTHON) {
                judgePython(code, testCases, submission, spjCode);
            } else {
                submission.setStatus(SubmissionStatus.CE);
                submission.setErrorInfo("不支持的语言");
            }
        } catch (Exception e) {
            submission.setStatus(SubmissionStatus.RE);
            // H-EXEC-1: 不暴露原始异常消息给用户（可能包含Docker路径/系统信息）
            submission.setErrorInfo("Runtime Error");
            logger.error("Judge error for submission {}: {}", submission.getId(), e.getMessage());
        }
    }

    private void judgeJava(String code, List<TestCase> testCases, Submission submission, String spjCode) throws Exception {
        String className = "Main";
        String tempDir = makeTempDir();
        File dir = new File(tempDir);
        String filePath = tempDir + "/" + className + ".java";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        // 编译
        if (SANDBOX_ENABLED) {
            Process compileProcess = sandboxExec(tempDir, 15000, 262144, false,
                    "javac", "/judge/" + className + ".java");
            int compResult = compileProcess.waitFor();
            String errorMessage = readStream(compileProcess.getErrorStream());
            if (compResult != 0) {
                submission.setStatus(SubmissionStatus.CE);
                submission.setErrorInfo(errorMessage);
                java.util.Map<String, Object> ceResult = new java.util.HashMap<>();
                ceResult.put("total", testCases.size()); ceResult.put("completed", 0);
                ceResult.put("results", new java.util.ArrayList<>());
                submission.setTestCaseResult(objectMapper.writeValueAsString(ceResult));
                submissionRepository.save(submission);
                cleanup(tempDir);
                return;
            }
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("javac", filePath);
            compilePb.directory(dir);
            Process compileProcess = compilePb.start();
            int compResult = compileProcess.waitFor();
            String errorMessage = readStream(compileProcess.getErrorStream());
            if (compResult != 0) {
                submission.setStatus(SubmissionStatus.CE);
                submission.setErrorInfo(errorMessage);
                java.util.Map<String, Object> ceResult = new java.util.HashMap<>();
                ceResult.put("total", testCases.size()); ceResult.put("completed", 0);
                ceResult.put("results", new java.util.ArrayList<>());
                submission.setTestCaseResult(objectMapper.writeValueAsString(ceResult));
                submissionRepository.save(submission);
                cleanup(tempDir);
                return;
            }
        }

        java.util.List<java.util.Map<String, Object>> results = new java.util.ArrayList<>();
        boolean allAc = true;
        int idx = 0;
        boolean oiMode = testCases.stream().anyMatch(tc -> tc.getScore() != null && tc.getScore() > 0);
        int totalScore = 0;

        // 编译 SPJ 程序（如果存在），所有 SPJ 测试点共用
        String spjInfo = null;
        if (spjCode != null && !spjCode.isEmpty()) {
            spjInfo = compileSpj(tempDir, spjCode);
            if (spjInfo == null) {
                logger.warn("SPJ 编译失败，SPJ 测试点将按 WA 处理");
            }
        }

        for (TestCase testCase : testCases) {
            idx++;

            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("index", idx);
            result.put("input", testCase.getInputData());
            result.put("expected", testCase.getOutputData());
            java.util.Map<String, Object> runResult = runJava(submission, dir, tempDir, testCase.getOutputData(), testCase.getInputData());
            int realTime = getDockerRealTimeMs(tempDir);
            result.put("time", realTime > 0 ? realTime : 1);
            result.put("memory", runResult.getOrDefault("memory", 0));

            // SPJ 模式：标准比对为 WA 时，用 SPJ 重新判定
            String status = (String) runResult.get("status");
            if ("WA".equals(status) && testCase.getJudgeMode() == JudgeMode.SPJ && spjInfo != null) {
                Problem prob = problemRepository.findById(submission.getProblemId()).orElse(null);
                int spjTimeMs = prob != null && prob.getTimeLimit() != null ? prob.getTimeLimit() : 1000;
                int spjMemKb = prob != null ? getMemoryLimitKb(prob) : 262144;
                String spjVerdict = runSpjComparison(spjInfo, tempDir,
                        (String) runResult.get("actual"), testCase.getOutputData(),
                        testCase.getInputData(), spjTimeMs, spjMemKb);
                status = spjVerdict;
                runResult.put("status", spjVerdict);
            }
            result.put("status", status);
            result.put("actual", runResult.get("actual"));

            boolean passed = "AC".equals(status);

            // OI 计分模式
            int tcScore = (testCase.getScore() != null) ? testCase.getScore() : 0;
            if (oiMode && tcScore > 0) {
                if (passed) {
                    totalScore += tcScore;
                    result.put("score", tcScore);
                } else {
                    result.put("score", 0);
                }
            }

            if (!passed) {
                allAc = false;
                result.put("error", submission.getErrorInfo());
                results.add(result);
                if (!oiMode) {
                    // ACM 模式：fail-fast，跳过剩余测试点
                    for (int i = idx + 1; i <= testCases.size(); i++) {
                        java.util.Map<String, Object> skipped = new java.util.HashMap<>();
                        skipped.put("index", i); skipped.put("status", "SKIPPED");
                        results.add(skipped);
                    }
                    java.util.Map<String, Object> finalResult = new java.util.HashMap<>();
                    finalResult.put("total", testCases.size());
                    finalResult.put("completed", idx);
                    finalResult.put("results", results);
                    submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
                    submissionRepository.saveAndFlush(submission);
                    break;
                }
                // OI 模式：继续判下一个测试点
            } else {
                results.add(result);
            }
            // Save intermediate progress
            java.util.Map<String, Object> progress = new java.util.HashMap<>();
            progress.put("total", testCases.size());
            progress.put("completed", idx);
            progress.put("results", new java.util.ArrayList<>(results));
            if (oiMode) progress.put("oiScore", totalScore);
            submission.setTestCaseResult(objectMapper.writeValueAsString(progress));
            submissionRepository.saveAndFlush(submission);
        }

        // Set final status
        if (allAc) {
            submission.setStatus(SubmissionStatus.AC);
        } else {
            for (java.util.Map<String, Object> r : results) {
                String s = (String) r.get("status");
                if (!"AC".equals(s) && !"SKIPPED".equals(s)) {
                    submission.setStatus(SubmissionStatus.valueOf(s)); break;
                }
            }
        }
        if (oiMode) submission.setScore(totalScore);
        java.util.Map<String, Object> finalResult = new java.util.HashMap<>();
        finalResult.put("total", testCases.size());
        finalResult.put("completed", results.size());
        finalResult.put("results", results);
        if (oiMode) finalResult.put("oiScore", totalScore);
        submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
        cleanup(tempDir);
    }

    private java.util.Map<String, Object> runJava(Submission submission, File dir, String tempDir, String expectedOutput, String testInput) throws Exception {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) { result.put("memory", 0); result.put("status", "RE"); result.put("actual", ""); return result; }
        int memKb = getMemoryLimitKb(problem);
        int timeMs = problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000;
        String memoryLimitParam = "-Xmx" + memKb + "k";
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, timeMs, memKb, true, "java", memoryLimitParam, "Main");
        } else {
            ProcessBuilder runPb = new ProcessBuilder("java", memoryLimitParam, "-cp", tempDir, "Main");
            runPb.directory(dir);
            runProcess = runPb.start();
        }
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(testInput.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
        boolean finisher = runProcess.waitFor(problem.getTimeLimit(), TimeUnit.MILLISECONDS);
        int dockerMemKb = SANDBOX_ENABLED ? collectDockerMemory(tempDir) : 0;
        if (!finisher) {
            runProcess.destroyForcibly();
            submission.setErrorInfo("Time Limit Exceeded");
            result.put("memory", dockerMemKb);
            result.put("status", "TLE"); result.put("actual", ""); return result;
        }
        String errorOutput = readStream(runProcess.getErrorStream());
        String actualOutput = readStream(runProcess.getInputStream()).trim();
        int exit = runProcess.exitValue();
        if (exit != 0) {
            if (errorOutput.contains("OutOfMemoryError") || dockerMemKb >= memKb) {
                submission.setErrorInfo("Memory Limit Exceeded");
                result.put("memory", Math.max(dockerMemKb, memKb));
                result.put("status", "MLE"); result.put("actual", actualOutput); return result;
            } else {
                submission.setErrorInfo(errorOutput);
                result.put("memory", dockerMemKb);
                result.put("status", "RE"); result.put("actual", actualOutput); return result;
            }
        }
        if (normalizeOutput(actualOutput).equals(normalizeOutput(expectedOutput))) {
            result.put("memory", dockerMemKb);
            result.put("status", "AC"); result.put("actual", actualOutput); return result;
        } else {
            result.put("memory", dockerMemKb);
            result.put("status", "WA"); result.put("actual", actualOutput); return result;
        }
    }

    private void judgeCpp(String code, List<TestCase> testCases, Submission submission, String spjCode) throws Exception {
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) return;
        String className = "Main";
        String tempDir = makeTempDir();
        File dir = new File(tempDir);
        String filePath = tempDir + "/" + className + ".cpp";
        String exePath = tempDir + "/" + className + ".exe";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        int compResult;
        String compileError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false,
                    "g++", "-std=c++17", "-O2", "/judge/" + className + ".cpp", "-o", "/judge/" + className);
            compResult = cp.waitFor();
            compileError = readStream(cp.getErrorStream());
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("g++", "-std=c++17", "-O2", filePath, "-o", exePath);
            compilePb.directory(dir);
            Process cp = compilePb.start();
            compResult = cp.waitFor();
            compileError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) {
            submission.setStatus(SubmissionStatus.CE);
            submission.setErrorInfo(compileError);
            java.util.Map<String, Object> ceResult = new java.util.HashMap<>();
            ceResult.put("total", testCases.size());
            ceResult.put("completed", 0);
            ceResult.put("results", new java.util.ArrayList<>());
            submission.setTestCaseResult(objectMapper.writeValueAsString(ceResult));
            submissionRepository.save(submission);
            cleanup(tempDir);
            return;
        }

        java.util.List<java.util.Map<String, Object>> results = new java.util.ArrayList<>();
        boolean allAc = true;
        int idx = 0;
        boolean oiMode = testCases.stream().anyMatch(tc -> tc.getScore() != null && tc.getScore() > 0);
        int totalScore = 0;

        // 编译 SPJ 程序（如果存在），所有 SPJ 测试点共用
        String spjInfo = null;
        if (spjCode != null && !spjCode.isEmpty()) {
            spjInfo = compileSpj(tempDir, spjCode);
            if (spjInfo == null) {
                logger.warn("SPJ 编译失败，SPJ 测试点将按 WA 处理");
            }
        }

        for (TestCase testCase : testCases) {
            idx++;

            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("index", idx);
            result.put("input", testCase.getInputData());
            result.put("expected", testCase.getOutputData());
            java.util.Map<String, Object> runResult = runcpp(problem, submission, exePath, tempDir, dir, testCase.getInputData(), testCase.getOutputData());
            int realTime = getDockerRealTimeMs(tempDir);
            result.put("time", realTime > 0 ? realTime : 1);
            result.put("memory", runResult.getOrDefault("memory", 0));

            // SPJ 模式：标准比对为 WA 时，用 SPJ 重新判定
            String status = (String) runResult.get("status");
            if ("WA".equals(status) && testCase.getJudgeMode() == JudgeMode.SPJ && spjInfo != null) {
                String spjVerdict = runSpjComparison(spjInfo, tempDir,
                        (String) runResult.get("actual"), testCase.getOutputData(),
                        testCase.getInputData(),
                        problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000,
                        getMemoryLimitKb(problem));
                status = spjVerdict;
                runResult.put("status", spjVerdict);
            }
            result.put("status", status);
            result.put("actual", runResult.get("actual"));

            boolean passed = "AC".equals(status);

            // OI 计分模式
            int tcScore = (testCase.getScore() != null) ? testCase.getScore() : 0;
            if (oiMode && tcScore > 0) {
                if (passed) {
                    totalScore += tcScore;
                    result.put("score", tcScore);
                } else {
                    result.put("score", 0);
                }
            }

            if (!passed) {
                allAc = false;
                result.put("error", submission.getErrorInfo());
                results.add(result);
                if (!oiMode) {
                    // ACM 模式：fail-fast，跳过剩余测试点
                    for (int i = idx + 1; i <= testCases.size(); i++) {
                        java.util.Map<String, Object> skipped = new java.util.HashMap<>();
                        skipped.put("index", i); skipped.put("status", "SKIPPED");
                        results.add(skipped);
                    }
                    java.util.Map<String, Object> finalFailed = new java.util.HashMap<>();
                    finalFailed.put("total", testCases.size());
                    finalFailed.put("completed", idx);
                    finalFailed.put("results", results);
                    submission.setTestCaseResult(objectMapper.writeValueAsString(finalFailed));
                    submissionRepository.saveAndFlush(submission);
                    break;
                }
                // OI 模式：继续判下一个测试点
            } else {
                results.add(result);
            }
            // Save intermediate progress
            java.util.Map<String, Object> progress = new java.util.HashMap<>();
            progress.put("total", testCases.size());
            progress.put("completed", idx);
            progress.put("results", new java.util.ArrayList<>(results));
            if (oiMode) progress.put("oiScore", totalScore);
            submission.setTestCaseResult(objectMapper.writeValueAsString(progress));
            submissionRepository.saveAndFlush(submission);
        }

        if (allAc) {
            submission.setStatus(SubmissionStatus.AC);
        } else {
            for (java.util.Map<String, Object> r : results) {
                String s = (String) r.get("status");
                if (!"AC".equals(s) && !"SKIPPED".equals(s)) {
                    submission.setStatus(SubmissionStatus.valueOf(s)); break;
                }
            }
        }
        if (oiMode) submission.setScore(totalScore);
        java.util.Map<String, Object> finalResult = new java.util.HashMap<>();
        finalResult.put("total", testCases.size());
        finalResult.put("completed", results.size());
        finalResult.put("results", results);
        if (oiMode) finalResult.put("oiScore", totalScore);
        submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
        cleanup(tempDir);
    }

    private java.util.Map<String, Object> runcpp(Problem problem, Submission submission, String exePath, String tempDir, File dir, String testInput, String sampleOutput) throws Exception {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int memKb = getMemoryLimitKb(problem);
        int timeMs = problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000;
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, timeMs, memKb, true, "/judge/Main");
        } else {
            ProcessBuilder runPb = new ProcessBuilder(exePath);
            runPb.directory(dir);
            runProcess = runPb.start();
        }
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(testInput.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
        boolean finisher = runProcess.waitFor(problem.getTimeLimit(), TimeUnit.MILLISECONDS);
        int dockerMemKb = SANDBOX_ENABLED ? collectDockerMemory(tempDir) : 0;
        if (!finisher) {
            runProcess.destroyForcibly();
            submission.setErrorInfo("Time Limit Exceeded");
            result.put("memory", dockerMemKb);
            result.put("status", "TLE"); result.put("actual", ""); return result;
        }
        String actualOutput = readStream(runProcess.getInputStream()).trim();
        String errsb = readStream(runProcess.getErrorStream());
        int exit = runProcess.exitValue();
        if (exit != 0) {
            // Docker OOM: kernel sends SIGKILL(9), container exit code = 128+9 = 137
            // Docker timeout wrapper exit code = 124
            if (exit == 137 || dockerMemKb >= memKb || (errsb != null && errsb.toLowerCase().contains("out of memory"))) {
                submission.setErrorInfo("Memory Limit Exceeded");
                result.put("memory", Math.max(dockerMemKb, memKb));
                result.put("status", "MLE"); result.put("actual", ""); return result;
            }
            if (exit == 124) {
                submission.setErrorInfo("Time Limit Exceeded (container timeout)");
                result.put("memory", dockerMemKb);
                result.put("status", "TLE"); result.put("actual", ""); return result;
            }
            submission.setErrorInfo(errsb);
            result.put("memory", dockerMemKb);
            result.put("status", "RE"); result.put("actual", ""); return result;
        }
        if (normalizeOutput(actualOutput).equals(normalizeOutput(sampleOutput))) {
            result.put("memory", dockerMemKb);
            result.put("status", "AC"); result.put("actual", actualOutput); return result;
        } else {
            result.put("memory", dockerMemKb);
            result.put("status", "WA"); result.put("actual", actualOutput); return result;
        }
    }

    // ==================== C (F35) ====================

    private void judgeC(String code, List<TestCase> testCases, Submission submission, String spjCode) throws Exception {
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) return;
        String tempDir = makeTempDir();
        File dir = new File(tempDir);
        String filePath = tempDir + "/Main.c";
        String exePath = tempDir + "/Main.exe";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        int compResult; String compileError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "gcc", "/judge/Main.c", "-o", "/judge/Main", "-O2", "-lm");
            compResult = cp.waitFor(); compileError = readStream(cp.getErrorStream());
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("gcc", filePath, "-o", exePath, "-O2", "-lm");
            compilePb.directory(dir); Process cp = compilePb.start();
            compResult = cp.waitFor(); compileError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) {
            submission.setStatus(SubmissionStatus.CE); submission.setErrorInfo(compileError);
            java.util.Map<String, Object> ceResult = new java.util.HashMap<>();
            ceResult.put("total", testCases.size()); ceResult.put("completed", 0);
            ceResult.put("results", new java.util.ArrayList<>());
            submission.setTestCaseResult(objectMapper.writeValueAsString(ceResult));
            submissionRepository.save(submission); cleanup(tempDir); return;
        }

        java.util.List<java.util.Map<String, Object>> results = new java.util.ArrayList<>();
        boolean allAc = true; int idx = 0;
        boolean oiMode = testCases.stream().anyMatch(tc -> tc.getScore() != null && tc.getScore() > 0);
        int totalScore = 0;

        String spjInfo = null;
        if (spjCode != null && !spjCode.isEmpty()) {
            spjInfo = compileSpj(tempDir, spjCode);
            if (spjInfo == null) { logger.warn("SPJ 编译失败，SPJ 测试点将按 WA 处理"); }
        }

        for (TestCase testCase : testCases) {
            idx++;
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("index", idx); result.put("input", testCase.getInputData()); result.put("expected", testCase.getOutputData());
            java.util.Map<String, Object> runResult = runC(problem, submission, tempDir, dir, testCase.getInputData(), testCase.getOutputData());
            int realTime = getDockerRealTimeMs(tempDir);
            result.put("time", realTime > 0 ? realTime : 1); result.put("memory", runResult.getOrDefault("memory", 0));

            String status = (String) runResult.get("status");
            if ("WA".equals(status) && testCase.getJudgeMode() == JudgeMode.SPJ && spjInfo != null) {
                String spjVerdict = runSpjComparison(spjInfo, tempDir, (String) runResult.get("actual"),
                        testCase.getOutputData(), testCase.getInputData(),
                        problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000,
                        getMemoryLimitKb(problem));
                status = spjVerdict; runResult.put("status", spjVerdict);
            }
            result.put("status", status); result.put("actual", runResult.get("actual"));

            boolean passed = "AC".equals(status);
            int tcScore = (testCase.getScore() != null) ? testCase.getScore() : 0;
            if (oiMode && tcScore > 0) { if (passed) { totalScore += tcScore; result.put("score", tcScore); } else { result.put("score", 0); } }

            if (!passed) {
                allAc = false; result.put("error", submission.getErrorInfo()); results.add(result);
                if (!oiMode) {
                    for (int i = idx + 1; i <= testCases.size(); i++) {
                        java.util.Map<String, Object> skipped = new java.util.HashMap<>();
                        skipped.put("index", i); skipped.put("status", "SKIPPED"); results.add(skipped);
                    }
                    java.util.Map<String, Object> finalFailed = new java.util.HashMap<>();
                    finalFailed.put("total", testCases.size()); finalFailed.put("completed", idx); finalFailed.put("results", results);
                    submission.setTestCaseResult(objectMapper.writeValueAsString(finalFailed));
                    submissionRepository.saveAndFlush(submission); break;
                }
            } else { results.add(result); }

            java.util.Map<String, Object> progress = new java.util.HashMap<>();
            progress.put("total", testCases.size()); progress.put("completed", idx);
            progress.put("results", new java.util.ArrayList<>(results));
            if (oiMode) progress.put("oiScore", totalScore);
            submission.setTestCaseResult(objectMapper.writeValueAsString(progress));
            submissionRepository.saveAndFlush(submission);
        }

        if (allAc) { submission.setStatus(SubmissionStatus.AC); }
        else {
            for (java.util.Map<String, Object> r : results) {
                String s = (String) r.get("status");
                if (!"AC".equals(s) && !"SKIPPED".equals(s)) { submission.setStatus(SubmissionStatus.valueOf(s)); break; }
            }
        }
        if (oiMode) submission.setScore(totalScore);
        java.util.Map<String, Object> finalResult = new java.util.HashMap<>();
        finalResult.put("total", testCases.size()); finalResult.put("completed", results.size()); finalResult.put("results", results);
        if (oiMode) finalResult.put("oiScore", totalScore);
        submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
        cleanup(tempDir);
    }

    private java.util.Map<String, Object> runC(Problem problem, Submission submission, String tempDir, File dir,
            String testInput, String sampleOutput) throws Exception {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int memKb = getMemoryLimitKb(problem);
        int timeMs = problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000;
        Process runProcess;
        if (SANDBOX_ENABLED) { runProcess = sandboxExec(tempDir, timeMs, memKb, true, "/judge/Main"); }
        else { runProcess = new ProcessBuilder(tempDir + "/Main.exe").directory(dir).start(); }
        try (OutputStream os = runProcess.getOutputStream()) { os.write(testInput.getBytes(StandardCharsets.UTF_8)); os.flush(); }
        boolean finisher = runProcess.waitFor(problem.getTimeLimit(), TimeUnit.MILLISECONDS);
        int dockerMemKb = SANDBOX_ENABLED ? collectDockerMemory(tempDir) : 0;
        if (!finisher) { runProcess.destroyForcibly(); submission.setErrorInfo("Time Limit Exceeded"); result.put("memory", dockerMemKb); result.put("status", "TLE"); result.put("actual", ""); return result; }
        String actualOutput = readStream(runProcess.getInputStream()).trim();
        String errsb = readStream(runProcess.getErrorStream());
        int exit = runProcess.exitValue();
        if (exit != 0) {
            if (exit == 137 || dockerMemKb >= memKb || (errsb != null && errsb.toLowerCase().contains("out of memory"))) {
                submission.setErrorInfo("Memory Limit Exceeded"); result.put("memory", Math.max(dockerMemKb, memKb)); result.put("status", "MLE"); result.put("actual", ""); return result;
            }
            if (exit == 124) { submission.setErrorInfo("Time Limit Exceeded (container timeout)"); result.put("memory", dockerMemKb); result.put("status", "TLE"); result.put("actual", ""); return result; }
            submission.setErrorInfo(errsb); result.put("memory", dockerMemKb); result.put("status", "RE"); result.put("actual", ""); return result;
        }
        if (normalizeOutput(actualOutput).equals(normalizeOutput(sampleOutput))) { result.put("memory", dockerMemKb); result.put("status", "AC"); result.put("actual", actualOutput); return result; }
        else { result.put("memory", dockerMemKb); result.put("status", "WA"); result.put("actual", actualOutput); return result; }
    }

    // ==================== Go (F35) ====================

    private void judgeGo(String code, List<TestCase> testCases, Submission submission, String spjCode) throws Exception {
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) return;
        String tempDir = makeTempDir();
        File dir = new File(tempDir);
        String filePath = tempDir + "/Main.go";
        String exePath = tempDir + "/Main.exe";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        int compResult; String compileError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "go", "build", "-o", "/judge/Main", "/judge/Main.go");
            compResult = cp.waitFor(); compileError = readStream(cp.getErrorStream());
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("go", "build", "-o", exePath, filePath);
            compilePb.directory(dir); Process cp = compilePb.start();
            compResult = cp.waitFor(); compileError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) {
            submission.setStatus(SubmissionStatus.CE); submission.setErrorInfo(compileError);
            java.util.Map<String, Object> ceResult = new java.util.HashMap<>();
            ceResult.put("total", testCases.size()); ceResult.put("completed", 0);
            ceResult.put("results", new java.util.ArrayList<>());
            submission.setTestCaseResult(objectMapper.writeValueAsString(ceResult));
            submissionRepository.save(submission); cleanup(tempDir); return;
        }

        java.util.List<java.util.Map<String, Object>> results = new java.util.ArrayList<>();
        boolean allAc = true; int idx = 0;
        boolean oiMode = testCases.stream().anyMatch(tc -> tc.getScore() != null && tc.getScore() > 0);
        int totalScore = 0;

        String spjInfo = null;
        if (spjCode != null && !spjCode.isEmpty()) {
            spjInfo = compileSpj(tempDir, spjCode);
            if (spjInfo == null) { logger.warn("SPJ 编译失败，SPJ 测试点将按 WA 处理"); }
        }

        for (TestCase testCase : testCases) {
            idx++;
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("index", idx); result.put("input", testCase.getInputData()); result.put("expected", testCase.getOutputData());
            java.util.Map<String, Object> runResult = runGo(problem, submission, tempDir, dir, testCase.getInputData(), testCase.getOutputData());
            int realTime = getDockerRealTimeMs(tempDir);
            result.put("time", realTime > 0 ? realTime : 1); result.put("memory", runResult.getOrDefault("memory", 0));

            String status = (String) runResult.get("status");
            if ("WA".equals(status) && testCase.getJudgeMode() == JudgeMode.SPJ && spjInfo != null) {
                String spjVerdict = runSpjComparison(spjInfo, tempDir, (String) runResult.get("actual"),
                        testCase.getOutputData(), testCase.getInputData(),
                        problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000,
                        getMemoryLimitKb(problem));
                status = spjVerdict; runResult.put("status", spjVerdict);
            }
            result.put("status", status); result.put("actual", runResult.get("actual"));

            boolean passed = "AC".equals(status);
            int tcScore = (testCase.getScore() != null) ? testCase.getScore() : 0;
            if (oiMode && tcScore > 0) { if (passed) { totalScore += tcScore; result.put("score", tcScore); } else { result.put("score", 0); } }

            if (!passed) {
                allAc = false; result.put("error", submission.getErrorInfo()); results.add(result);
                if (!oiMode) {
                    for (int i = idx + 1; i <= testCases.size(); i++) {
                        java.util.Map<String, Object> skipped = new java.util.HashMap<>();
                        skipped.put("index", i); skipped.put("status", "SKIPPED"); results.add(skipped);
                    }
                    java.util.Map<String, Object> finalFailed = new java.util.HashMap<>();
                    finalFailed.put("total", testCases.size()); finalFailed.put("completed", idx); finalFailed.put("results", results);
                    submission.setTestCaseResult(objectMapper.writeValueAsString(finalFailed));
                    submissionRepository.saveAndFlush(submission); break;
                }
            } else { results.add(result); }

            java.util.Map<String, Object> progress = new java.util.HashMap<>();
            progress.put("total", testCases.size()); progress.put("completed", idx);
            progress.put("results", new java.util.ArrayList<>(results));
            if (oiMode) progress.put("oiScore", totalScore);
            submission.setTestCaseResult(objectMapper.writeValueAsString(progress));
            submissionRepository.saveAndFlush(submission);
        }

        if (allAc) { submission.setStatus(SubmissionStatus.AC); }
        else {
            for (java.util.Map<String, Object> r : results) {
                String s = (String) r.get("status");
                if (!"AC".equals(s) && !"SKIPPED".equals(s)) { submission.setStatus(SubmissionStatus.valueOf(s)); break; }
            }
        }
        if (oiMode) submission.setScore(totalScore);
        java.util.Map<String, Object> finalResult = new java.util.HashMap<>();
        finalResult.put("total", testCases.size()); finalResult.put("completed", results.size()); finalResult.put("results", results);
        if (oiMode) finalResult.put("oiScore", totalScore);
        submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
        cleanup(tempDir);
    }

    private java.util.Map<String, Object> runGo(Problem problem, Submission submission, String tempDir, File dir,
            String testInput, String sampleOutput) throws Exception {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        int memKb = getMemoryLimitKb(problem);
        int timeMs = problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000;
        Process runProcess;
        if (SANDBOX_ENABLED) { runProcess = sandboxExec(tempDir, timeMs, memKb, true, "/judge/Main"); }
        else { runProcess = new ProcessBuilder(tempDir + "/Main.exe").directory(dir).start(); }
        try (OutputStream os = runProcess.getOutputStream()) { os.write(testInput.getBytes(StandardCharsets.UTF_8)); os.flush(); }
        boolean finisher = runProcess.waitFor(problem.getTimeLimit(), TimeUnit.MILLISECONDS);
        int dockerMemKb = SANDBOX_ENABLED ? collectDockerMemory(tempDir) : 0;
        if (!finisher) { runProcess.destroyForcibly(); submission.setErrorInfo("Time Limit Exceeded"); result.put("memory", dockerMemKb); result.put("status", "TLE"); result.put("actual", ""); return result; }
        String actualOutput = readStream(runProcess.getInputStream()).trim();
        String errsb = readStream(runProcess.getErrorStream());
        int exit = runProcess.exitValue();
        if (exit != 0) {
            if (exit == 137 || dockerMemKb >= memKb || (errsb != null && errsb.toLowerCase().contains("out of memory"))) {
                submission.setErrorInfo("Memory Limit Exceeded"); result.put("memory", Math.max(dockerMemKb, memKb)); result.put("status", "MLE"); result.put("actual", ""); return result;
            }
            if (exit == 124) { submission.setErrorInfo("Time Limit Exceeded (container timeout)"); result.put("memory", dockerMemKb); result.put("status", "TLE"); result.put("actual", ""); return result; }
            submission.setErrorInfo(errsb); result.put("memory", dockerMemKb); result.put("status", "RE"); result.put("actual", ""); return result;
        }
        if (normalizeOutput(actualOutput).equals(normalizeOutput(sampleOutput))) { result.put("memory", dockerMemKb); result.put("status", "AC"); result.put("actual", actualOutput); return result; }
        else { result.put("memory", dockerMemKb); result.put("status", "WA"); result.put("actual", actualOutput); return result; }
    }

    public Map<String, Object> runCode(String language, String code, String input) {
        Map<String, Object> result = new HashMap<>();
        // C1: 不通过 Docker 沙箱时拒绝执行用户代码（RCE 风险）
        if (!SANDBOX_ENABLED) {
            result.put("output", "判题服务不可用：Docker 沙箱未启动。");
            return result;
        }
        // H22: 并发上限 — 超过等待或拒绝
        try {
            if (!runCodeSemaphore.tryAcquire(5, java.util.concurrent.TimeUnit.SECONDS)) {
                result.put("output", "系统繁忙，请稍后再试");
                return result;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            result.put("output", "请求被中断");
            return result;
        }
        String tempDir = null;
        try {
            tempDir = makeTempDir("oj/run");
            java.util.Map<String, Object> runResult;
            if ("java".equals(language)) {
                runResult = runJavaCode(code, input, tempDir);
            } else if ("cpp".equals(language)) {
                runResult = runCppCode(code, input, tempDir);
            } else if ("c".equals(language)) {
                runResult = runCCode(code, input, tempDir);
            } else if ("go".equals(language)) {
                runResult = runGoCode(code, input, tempDir);
            } else if ("python".equals(language) || "Python".equals(language)) {
                runResult = runPythonCode(code, input, tempDir);
            } else {
                result.put("output", "不支持的语言: " + language);
                runResult = result;
            }
            return runResult;
        } catch (Exception e) {
            result.put("output", "运行错误: " + e.getMessage());
            return result;
        } finally {
            cleanup(tempDir);
            runCodeSemaphore.release();
        }
    }

    private Map<String, Object> runJavaCode(String code, String input, String tempDir) throws Exception {
        Map<String, Object> result = new HashMap<>();
        String filePath = tempDir + "/Main.java";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        // 编译
        int compResult;
        String compError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "javac", "/judge/Main.java");
            compResult = cp.waitFor();
            compError = readStream(cp.getErrorStream());
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("javac", filePath);
            compilePb.directory(new File(tempDir));
            Process cp = compilePb.start();
            compResult = cp.waitFor();
            compError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) {
            result.put("output", "编译错误:\n" + compError);
            return result;
        }

        // 执行
        long start = System.nanoTime();
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, 5000, 262144, true, "java", "-Xmx256m", "Main");
        } else {
            ProcessBuilder runPb = new ProcessBuilder("java", "-Xmx256m", "-cp", tempDir, "Main");
            runPb.directory(new File(tempDir));
            runProcess = runPb.start();
        }
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(input.getBytes(StandardCharsets.UTF_8)); os.flush();
        }
        if (!runProcess.waitFor(5, TimeUnit.SECONDS)) {
            runProcess.destroyForcibly();
            result.put("output", "运行超时 (5s)");
            return result;
        }
        long elapsed = (System.nanoTime() - start) / 1000000;
        result.put("timeUsed", elapsed);
        result.put("memoryUsed", 0);
        String err = readStream(runProcess.getErrorStream());
        int exitCode = runProcess.exitValue();
        if (exitCode != 0) {
            if (exitCode == 137 || (err != null && err.toLowerCase().contains("out of memory"))) {
                result.put("output", "内存超限 (OOM)");
            } else if (exitCode == 124) {
                result.put("output", "运行超时 (容器超时)");
            } else {
                result.put("output", err.isEmpty() ? "Runtime Error" : err);
            }
            return result;
        }
        result.put("output", readStream(runProcess.getInputStream()));
        return result;
    }

    private Map<String, Object> runCppCode(String code, String input, String tempDir) throws Exception {
        Map<String, Object> result = new HashMap<>();
        String filePath = tempDir + "/Main.cpp";
        String exePath = tempDir + "/Main.exe";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        // 编译
        int compResult;
        String compError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "g++", "-std=c++17", "-O2", "/judge/Main.cpp", "-o", "/judge/Main");
            compResult = cp.waitFor();
            compError = readStream(cp.getErrorStream());
        } else {
            ProcessBuilder compilePb = new ProcessBuilder("g++", "-std=c++17", "-O2", filePath, "-o", exePath);
            compilePb.directory(new File(tempDir));
            Process cp = compilePb.start();
            compResult = cp.waitFor();
            compError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) {
            result.put("output", "编译错误:\n" + compError);
            return result;
        }

        // 执行
        long start = System.nanoTime();
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, 5000, 262144, true, "/judge/Main");
        } else {
            runProcess = new ProcessBuilder(exePath).directory(new File(tempDir)).start();
        }
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(input.getBytes(StandardCharsets.UTF_8)); os.flush();
        }
        if (!runProcess.waitFor(5, TimeUnit.SECONDS)) {
            runProcess.destroyForcibly();
            result.put("output", "运行超时 (5s)");
            return result;
        }
        long elapsed = (System.nanoTime() - start) / 1000000;
        result.put("timeUsed", elapsed);
        result.put("memoryUsed", 0);
        String err = readStream(runProcess.getErrorStream());
        int exitCode = runProcess.exitValue();
        if (exitCode != 0) {
            if (exitCode == 137 || (err != null && err.toLowerCase().contains("out of memory"))) {
                result.put("output", "内存超限 (OOM)");
            } else if (exitCode == 124) {
                result.put("output", "运行超时 (容器超时)");
            } else {
                result.put("output", err.isEmpty() ? "Runtime Error" : err);
            }
            return result;
        }
        result.put("output", readStream(runProcess.getInputStream()));
        return result;
    }

    private Map<String, Object> runCCode(String code, String input, String tempDir) throws Exception {
        Map<String, Object> result = new HashMap<>();
        String filePath = tempDir + "/Main.c";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        int compResult; String compError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "gcc", "/judge/Main.c", "-o", "/judge/Main", "-O2", "-lm");
            compResult = cp.waitFor(); compError = readStream(cp.getErrorStream());
        } else {
            String exePath = tempDir + "/Main.exe";
            ProcessBuilder compilePb = new ProcessBuilder("gcc", filePath, "-o", exePath, "-O2", "-lm");
            compilePb.directory(new File(tempDir));
            Process cp = compilePb.start(); compResult = cp.waitFor(); compError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) { result.put("output", "编译错误:\n" + compError); return result; }

        long start = System.nanoTime();
        Process runProcess;
        if (SANDBOX_ENABLED) { runProcess = sandboxExec(tempDir, 5000, 262144, true, "/judge/Main"); }
        else { runProcess = new ProcessBuilder(tempDir + "/Main.exe").directory(new File(tempDir)).start(); }
        try (OutputStream os = runProcess.getOutputStream()) { os.write(input.getBytes(StandardCharsets.UTF_8)); os.flush(); }
        if (!runProcess.waitFor(5, TimeUnit.SECONDS)) { runProcess.destroyForcibly(); result.put("output", "运行超时 (5s)"); return result; }
        long elapsed = (System.nanoTime() - start) / 1000000;
        result.put("timeUsed", elapsed); result.put("memoryUsed", 0);
        String err = readStream(runProcess.getErrorStream());
        int exitCode = runProcess.exitValue();
        if (exitCode != 0) {
            if (exitCode == 137 || (err != null && err.toLowerCase().contains("out of memory"))) { result.put("output", "内存超限 (OOM)"); }
            else if (exitCode == 124) { result.put("output", "运行超时 (容器超时)"); }
            else { result.put("output", err.isEmpty() ? "Runtime Error" : err); }
            return result;
        }
        result.put("output", readStream(runProcess.getInputStream()));
        return result;
    }

    private Map<String, Object> runGoCode(String code, String input, String tempDir) throws Exception {
        Map<String, Object> result = new HashMap<>();
        String filePath = tempDir + "/Main.go";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        int compResult; String compError;
        if (SANDBOX_ENABLED) {
            Process cp = sandboxExec(tempDir, 15000, 262144, false, "go", "build", "-o", "/judge/Main", "/judge/Main.go");
            compResult = cp.waitFor(); compError = readStream(cp.getErrorStream());
        } else {
            String exePath = tempDir + "/Main.exe";
            ProcessBuilder compilePb = new ProcessBuilder("go", "build", "-o", exePath, filePath);
            compilePb.directory(new File(tempDir));
            Process cp = compilePb.start(); compResult = cp.waitFor(); compError = readStream(cp.getErrorStream());
        }
        if (compResult != 0) { result.put("output", "编译错误:\n" + compError); return result; }

        long start = System.nanoTime();
        Process runProcess;
        if (SANDBOX_ENABLED) { runProcess = sandboxExec(tempDir, 5000, 262144, true, "/judge/Main"); }
        else { runProcess = new ProcessBuilder(tempDir + "/Main.exe").directory(new File(tempDir)).start(); }
        try (OutputStream os = runProcess.getOutputStream()) { os.write(input.getBytes(StandardCharsets.UTF_8)); os.flush(); }
        if (!runProcess.waitFor(5, TimeUnit.SECONDS)) { runProcess.destroyForcibly(); result.put("output", "运行超时 (5s)"); return result; }
        long elapsed = (System.nanoTime() - start) / 1000000;
        result.put("timeUsed", elapsed); result.put("memoryUsed", 0);
        String err = readStream(runProcess.getErrorStream());
        int exitCode = runProcess.exitValue();
        if (exitCode != 0) {
            if (exitCode == 137 || (err != null && err.toLowerCase().contains("out of memory"))) { result.put("output", "内存超限 (OOM)"); }
            else if (exitCode == 124) { result.put("output", "运行超时 (容器超时)"); }
            else { result.put("output", err.isEmpty() ? "Runtime Error" : err); }
            return result;
        }
        result.put("output", readStream(runProcess.getInputStream()));
        return result;
    }

    private Map<String, Object> runPythonCode(String code, String input, String tempDir) throws Exception {
        Map<String, Object> result = new HashMap<>();
        String filePath = tempDir + "/Main.py";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        // Python 不需要编译，直接运行
        long start = System.nanoTime();
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, 5000, 262144, true, "python3", "/judge/Main.py");
        } else {
            ProcessBuilder runPb = new ProcessBuilder("python3", filePath);
            runPb.directory(new File(tempDir));
            runProcess = runPb.start();
        }
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(input.getBytes(StandardCharsets.UTF_8)); os.flush();
        }
        if (!runProcess.waitFor(5, TimeUnit.SECONDS)) {
            runProcess.destroyForcibly();
            result.put("output", "运行超时 (5s)");
            return result;
        }
        long elapsed = (System.nanoTime() - start) / 1000000;
        result.put("timeUsed", elapsed);
        result.put("memoryUsed", 0);
        String err = readStream(runProcess.getErrorStream());
        int exitCode = runProcess.exitValue();
        if (exitCode != 0) {
            if (exitCode == 137 || (err != null && err.toLowerCase().contains("memory"))) {
                result.put("output", "内存超限 (OOM)");
            } else {
                result.put("output", err.isEmpty() ? "Runtime Error" : err);
            }
            return result;
        }
        result.put("output", readStream(runProcess.getInputStream()));
        return result;
    }

    private void judgePython(String code, List<TestCase> testCases, Submission submission, String spjCode) throws Exception {
        String className = "Main";
        String tempDir = makeTempDir();
        File dir = new File(tempDir);
        String filePath = tempDir + "/" + className + ".py";
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8)) { writer.write(code); }

        // Python 不需要编译，直接运行
        List<Map<String, Object>> results = new ArrayList<>();
        boolean allAc = true;
        int idx = 0;
        boolean oiMode = testCases.stream().anyMatch(tc -> tc.getScore() != null && tc.getScore() > 0);
        int totalScore = 0;

        // 编译 SPJ 程序（如果存在），所有 SPJ 测试点共用
        String spjInfo = null;
        if (spjCode != null && !spjCode.isEmpty()) {
            spjInfo = compileSpj(tempDir, spjCode);
            if (spjInfo == null) {
                logger.warn("SPJ 编译失败，SPJ 测试点将按 WA 处理");
            }
        }

        for (TestCase testCase : testCases) {
            idx++;
            Map<String, Object> result = new HashMap<>();
            result.put("index", idx);
            result.put("input", testCase.getInputData());
            result.put("expected", testCase.getOutputData());
            Map<String, Object> runResult = runPython(submission, dir, tempDir, testCase.getInputData(),
                    testCase.getOutputData());
            int realTime = getDockerRealTimeMs(tempDir);
            result.put("time", realTime > 0 ? realTime : 1);
            result.put("memory", runResult.getOrDefault("memory", 0));

            // SPJ 模式：标准比对为 WA 时，用 SPJ 重新判定
            String status = (String) runResult.get("status");
            if ("WA".equals(status) && testCase.getJudgeMode() == JudgeMode.SPJ && spjInfo != null) {
                Problem prob = problemRepository.findById(submission.getProblemId()).orElse(null);
                int spjTimeMs = prob != null && prob.getTimeLimit() != null ? prob.getTimeLimit() : 1000;
                int spjMemKb = prob != null ? getMemoryLimitKb(prob) : 262144;
                String spjVerdict = runSpjComparison(spjInfo, tempDir,
                        (String) runResult.get("actual"), testCase.getOutputData(),
                        testCase.getInputData(), spjTimeMs, spjMemKb);
                status = spjVerdict;
                runResult.put("status", spjVerdict);
            }
            result.put("status", status);
            result.put("actual", runResult.get("actual"));

            boolean passed = "AC".equals(status);

            // OI 计分模式
            int tcScore = (testCase.getScore() != null) ? testCase.getScore() : 0;
            if (oiMode && tcScore > 0) {
                if (passed) {
                    totalScore += tcScore;
                    result.put("score", tcScore);
                } else {
                    result.put("score", 0);
                }
            }

            if (!passed) {
                allAc = false;
                result.put("error", submission.getErrorInfo());
                results.add(result);
                if (!oiMode) {
                    // ACM 模式：fail-fast，跳过剩余测试点
                    for (int i = idx + 1; i <= testCases.size(); i++) {
                        Map<String, Object> skipped = new HashMap<>();
                        skipped.put("index", i);
                        skipped.put("status", "SKIPPED");
                        results.add(skipped);
                    }
                    Map<String, Object> finalFailed = new HashMap<>();
                    finalFailed.put("total", testCases.size());
                    finalFailed.put("completed", idx);
                    finalFailed.put("results", results);
                    submission.setTestCaseResult(objectMapper.writeValueAsString(finalFailed));
                    submissionRepository.saveAndFlush(submission);
                    break;
                }
                // OI 模式：继续判下一个测试点
            } else {
                results.add(result);
            }
            // 保存中间进度
            Map<String, Object> progress = new HashMap<>();
            progress.put("total", testCases.size());
            progress.put("completed", idx);
            progress.put("results", new ArrayList<>(results));
            if (oiMode) progress.put("oiScore", totalScore);
            submission.setTestCaseResult(objectMapper.writeValueAsString(progress));
            submissionRepository.saveAndFlush(submission);
        }

        if (allAc) {
            submission.setStatus(SubmissionStatus.AC);
        } else {
            for (Map<String, Object> r : results) {
                String s = (String) r.get("status");
                if (!"AC".equals(s) && !"SKIPPED".equals(s)) {
                    submission.setStatus(SubmissionStatus.valueOf(s));
                    break;
                }
            }
        }
        if (oiMode) submission.setScore(totalScore);
        // 最终结果
        Map<String, Object> finalResult = new HashMap<>();
        finalResult.put("total", testCases.size());
        finalResult.put("completed", results.size());
        finalResult.put("results", results);
        if (oiMode) finalResult.put("oiScore", totalScore);
        submission.setTestCaseResult(objectMapper.writeValueAsString(finalResult));
        cleanup(tempDir);
    }

    private Map<String, Object> runPython(Submission submission, File dir, String tempDir, String testInput,
            String expectedOutput) throws Exception {
        Map<String, Object> result = new HashMap<>();
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) {
            result.put("memory", 0);
            result.put("status", "RE");
            result.put("actual", "");
            return result;
        }

        String filePath = tempDir + "/Main.py";
        int memKb = getMemoryLimitKb(problem);
        int timeMs = problem.getTimeLimit() != null ? problem.getTimeLimit() : 1000;
        Process runProcess;
        if (SANDBOX_ENABLED) {
            runProcess = sandboxExec(tempDir, timeMs, memKb, true, "python3", "/judge/Main.py");
        } else {
            ProcessBuilder runPb = new ProcessBuilder("python3", filePath);
            runPb.directory(dir);
            runProcess = runPb.start();
        }

        // 写入输入
        try (OutputStream os = runProcess.getOutputStream()) {
            os.write(testInput.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        boolean finished = runProcess.waitFor(problem.getTimeLimit(), TimeUnit.MILLISECONDS);
        int dockerMemKb = SANDBOX_ENABLED ? collectDockerMemory(tempDir) : 0;
        if (!finished) {
            runProcess.destroyForcibly();
            submission.setErrorInfo("Time Limit Exceeded");
            result.put("memory", dockerMemKb);
            result.put("status", "TLE");
            result.put("actual", "");
            return result;
        }

        String errorOutput = readStream(runProcess.getErrorStream());
        String actualOutput = readStream(runProcess.getInputStream()).trim();
        int exit = runProcess.exitValue();

        if (exit != 0) {
            // Python 内存错误通常也是 MemoryError，但错误信息中会包含
            if (errorOutput.contains("MemoryError") || dockerMemKb >= memKb) {
                submission.setErrorInfo("Memory Limit Exceeded");
                result.put("memory", Math.max(dockerMemKb, memKb));
                result.put("status", "MLE");
                result.put("actual", actualOutput);
                return result;
            } else {
                submission.setErrorInfo(errorOutput);
                result.put("memory", dockerMemKb);
                result.put("status", "RE");
                result.put("actual", actualOutput);
                return result;
            }
        }

        // 比较输出
        if (normalizeOutput(actualOutput).equals(normalizeOutput(expectedOutput))) {
            result.put("memory", dockerMemKb);
            result.put("status", "AC");
            result.put("actual", actualOutput);
            return result;
        } else {
            result.put("memory", dockerMemKb);
            result.put("status", "WA");
            result.put("actual", actualOutput);
            return result;
        }
    }
    private static String getRealTmpDir() {
        // Windows MSYS2 会把 java.io.tmpdir 设成 /tmp，CreateProcess 不认识
        // 优先取 Windows 环境变量 TMP/TEMP，否则用 java.io.tmpdir
        for (String key : new String[]{"TMP", "TEMP"}) {
            String v = System.getenv(key);
            if (v != null && !v.isEmpty() && !v.startsWith("/")) return v;
        }
        String tmp = System.getProperty("java.io.tmpdir");
        if (tmp != null && !tmp.startsWith("/")) return tmp;
        // Linux/Docker: /tmp 是真实路径，直接用
        return tmp != null ? tmp : "/tmp";
    }

    private String makeTempDir() throws IOException {
        return makeTempDir("oj");
    }

    private String makeTempDir(String subdir) throws IOException {
        File dir = new File(REAL_TMP, subdir + "/" + UUID.randomUUID().toString());
        dir.mkdirs();
        return dir.getAbsolutePath();
    }

    private void cleanup(String tempDir) {
        if (tempDir == null) return;
        File dir = new File(tempDir);
        if (dir.exists()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (!f.delete()) {
                        logger.warn("删除临时文件失败: {}", f.getAbsolutePath());
                    }
                }
            }
            if (!dir.delete()) {
                logger.warn("删除临时目录失败: {}", dir.getAbsolutePath());
            }
        }
    }

    private String readStream(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            String line;
            int maxLines = 10000; // M16: 防止恶意输出导致 OOM
            int count = 0;
            while ((line = br.readLine()) != null && count < maxLines) {
                sb.append(line).append("\n");
                count++;
            }
            if (count >= maxLines) sb.append("... (output truncated at ").append(maxLines).append(" lines)");
        }
        return sb.toString();
    }

    // ==================== SPJ (Special Judge) ====================

    /** 检测 SPJ 程序语言 */
    private String detectSpjLanguage(String code) {
        if (code == null || code.trim().isEmpty()) return null;
        if (code.contains("#include") || code.contains("int main")) return "cpp";
        return "python";
    }

    /**
     * 编译 SPJ 程序，返回 "cpp:/path/to/spj" 或 "python:/path/to/spj.py"，失败返回 null
     */
    private String compileSpj(String tempDir, String spjCode) {
        if (spjCode == null || spjCode.trim().isEmpty()) return null;
        String lang = detectSpjLanguage(spjCode);
        if (lang == null) return null;

        try {
            if ("python".equals(lang)) {
                String pyPath = tempDir + "/spj.py";
                try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(pyPath), StandardCharsets.UTF_8)) {
                    w.write(spjCode);
                }
                return "python:" + pyPath;
            } else {
                // C++
                String cppPath = tempDir + "/spj.cpp";
                try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(cppPath), StandardCharsets.UTF_8)) {
                    w.write(spjCode);
                }
                int compResult;
                String compError;
                if (SANDBOX_ENABLED) {
                    Process cp = sandboxExec(tempDir, 15000, 262144, false,
                            "g++", "-std=c++17", "-O2", "/judge/spj.cpp", "-o", "/judge/spj", "-O2");
                    compResult = cp.waitFor();
                    compError = readStream(cp.getErrorStream());
                } else {
                    String exePath = tempDir + "/spj";
                    ProcessBuilder pb = new ProcessBuilder("g++", cppPath, "-o", exePath, "-O2");
                    pb.directory(new File(tempDir));
                    Process cp = pb.start();
                    compResult = cp.waitFor();
                    compError = readStream(cp.getErrorStream());
                }
                if (compResult != 0) {
                    logger.error("SPJ 编译失败: {}", compError);
                    return null;
                }
                return "cpp:" + tempDir + "/spj";
            }
        } catch (Exception e) {
            logger.error("SPJ 编译异常", e);
            return null;
        }
    }

    /**
     * 运行 SPJ 判题比较。
     * SPJ 程序从 stdin 读取三部分（用分隔行隔开）：
     *   1. 选手输出
     *   2. ---EXPECTED---
     *   3. 期望输出
     *   4. ---INPUT---
     *   5. 输入数据
     * SPJ 程序 exitCode: 0=AC, 1=WA, 2=PE
     *
     * @return "AC" / "WA" / "PE"
     */
    private String runSpjComparison(String spjInfo, String tempDir, String userOutput,
                                     String expectedOutput, String inputData,
                                     int timeMs, int memKb) {
        String[] parts = spjInfo.split(":", 2);
        String lang = parts[0];
        String path = parts[1];

        try {
            Process spjProc;
            if ("python".equals(lang)) {
                if (SANDBOX_ENABLED) {
                    spjProc = sandboxExec(tempDir, Math.max(timeMs, 5000), Math.max(memKb, 262144),
                            true, "python3", "/judge/spj.py");
                } else {
                    spjProc = new ProcessBuilder("python3", path).start();
                }
            } else {
                if (SANDBOX_ENABLED) {
                    spjProc = sandboxExec(tempDir, Math.max(timeMs, 5000), Math.max(memKb, 262144),
                            true, "/judge/spj");
                } else {
                    spjProc = new ProcessBuilder(path).start();
                }
            }

            // 写入 SPJ 输入：选手输出 + 期望输出 + 输入数据
            try (OutputStream os = spjProc.getOutputStream();
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8))) {
                writer.write(userOutput != null ? userOutput : "");
                writer.newLine();
                writer.write("---EXPECTED---");
                writer.newLine();
                writer.write(expectedOutput != null ? expectedOutput : "");
                writer.newLine();
                writer.write("---INPUT---");
                writer.newLine();
                writer.write(inputData != null ? inputData : "");
                writer.flush();
            }

            boolean finished = spjProc.waitFor(Math.max(timeMs, 5000) + 5000, TimeUnit.MILLISECONDS);
            if (!finished) {
                spjProc.destroyForcibly();
                logger.warn("SPJ 执行超时");
                return "WA";
            }

            int exitCode = spjProc.exitValue();
            switch (exitCode) {
                case 0: return "AC";
                case 1: return "WA";
                case 2: return "PE";
                default:
                    logger.warn("SPJ 未知退出码: {}", exitCode);
                    return "WA";
            }
        } catch (Exception e) {
            logger.error("SPJ 执行异常", e);
            return "WA";
        }
    }

    /** 规范化输出用于比对：统一换行符、去除首尾空白、逐行去除行末空格 */
    private String normalizeOutput(String s) {
        if (s == null) return "";
        return s.replace("\r\n", "\n")       // Windows → Unix 换行
                .replace("\r", "\n")          // 旧 Mac 换行
                .replaceAll("[ \\t]+\\n", "\n") // M19: 去除行尾空格
                .trim();                       // 去除首尾空白
    }
}
