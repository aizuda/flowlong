/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.entity.FlwTask;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import test.mysql.config.InstanceLockedTaskExecutor;

import java.util.List;
import java.util.concurrent.*;

/**
 * Concurrent execution tests for parallel workflow branches.
 */
public class TestParallelNodeConcurrency extends MysqlTest {

    @Autowired
    private InstanceLockedTaskExecutor lockedTaskExecutor;


//    可以在业务服务层封装执行入口：
//    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
//    public boolean executeTask(Long taskId, FlowCreator creator, Map<String, Object> args) {
//        FlwTask task = flowLongEngine.queryService().getTask(taskId);
//        Long instanceId = task.getInstanceId();
//
//        flowLongEngine.runtimeService().getInstanceForUpdateById(instanceId); // SELECT * FROM flw_instance WHERE id = ? FOR UPDATE
//        return flowLongEngine.executeTask(taskId, creator, args);
//    }

    @Test
    public void testConcurrentBranchesWithInstanceLock() {
        processId = this.deployByResource("test/parallelProcess.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            List<FlwTask> tasks = flowLongEngine.queryService().getTasksByInstanceId(instance.getId());
            FlwTask branchOne = tasks.stream().filter(t -> "k004".equals(t.getTaskKey())).findFirst().get();
            FlwTask branchTwo = tasks.stream().filter(t -> "k003".equals(t.getTaskKey())).findFirst().get();

            CountDownLatch firstHasLock = new CountDownLatch(1);
            CountDownLatch releaseFirst = new CountDownLatch(1);
            CountDownLatch secondIsAboutToLock = new CountDownLatch(1);
            CountDownLatch secondHasLock = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(2);
            try {
                Future<Boolean> first = executor.submit(() -> lockedTaskExecutor.executeTask(
                        branchOne.getId(), test3Creator, null, () -> {
                            firstHasLock.countDown();
                            await(releaseFirst);
                        }));
                Assertions.assertTrue(firstHasLock.await(10, TimeUnit.SECONDS), "first execution should acquire the instance lock");

                Future<Boolean> second = executor.submit(() -> lockedTaskExecutor.executeTask(
                        branchTwo.getId(), test2Creator, secondIsAboutToLock::countDown, secondHasLock::countDown));
                Assertions.assertTrue(secondIsAboutToLock.await(10, TimeUnit.SECONDS), "second execution should reach the lock");
                Assertions.assertFalse(secondHasLock.await(300, TimeUnit.MILLISECONDS),
                        "second execution must wait while the first transaction owns the instance lock");

                releaseFirst.countDown();
                Assertions.assertTrue(secondHasLock.await(10, TimeUnit.SECONDS), "second execution should acquire the lock after commit");
                Assertions.assertTrue(first.get(10, TimeUnit.SECONDS));
                Assertions.assertTrue(second.get(10, TimeUnit.SECONDS));
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                releaseFirst.countDown();
                executor.shutdownNow();
            }

            Assertions.assertTrue(flowLongEngine.queryService().getTasksByInstanceId(instance.getId()).isEmpty(),
                    "both parallel branches should complete and advance the workflow");
        });
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to release the first workflow execution");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to release the first workflow execution", e);
        }
    }
}
