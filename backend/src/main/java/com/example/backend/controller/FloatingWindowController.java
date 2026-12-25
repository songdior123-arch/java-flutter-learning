package com.example.backend.controller;

import com.example.backend.service.FloatingWindowService;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 飘窗功能 REST 接口。
 *
 * <p>接口一览：
 * <ul>
 *   <li>POST /api/floating/start   启动飘窗（body: {"durationSeconds": 30}）</li>
 *   <li>GET  /api/floating/status  查询状态（前端每秒轮询）</li>
 *   <li>POST /api/floating/stop    手动停止</li>
 * </ul>
 *
 * <p>学习要点：Controller 只负责接收请求、参数、异常转换，
 * 真正的 Redis 操作都在 FloatingWindowService 里，职责分明。
 */
@RestController
@RequestMapping("/api/floating")
public class FloatingWindowController {

    private final FloatingWindowService floatingWindowService;

    public FloatingWindowController(FloatingWindowService floatingWindowService) {
        this.floatingWindowService = floatingWindowService;
    }

    /**
     * 启动飘窗。
     *
     * <p>请求示例：
     * <pre>
     * POST /api/floating/start
     * Content-Type: application/json
     * {"durationSeconds": 30}
     * </pre>
     *
     * @param body 至少包含 durationSeconds 字段
     */
    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody Map<String, Object> body) {
        Object raw = body.get("durationSeconds");
        if (raw == null) {
            throw new IllegalArgumentException("缺少参数 durationSeconds");
        }
        // 前端可能传数字或字符串，统一转成 int
        int durationSeconds = Integer.parseInt(String.valueOf(raw));
        return floatingWindowService.start(durationSeconds);
    }

    /** 查询飘窗当前状态（剩余秒数由 Redis TTL 提供） */
    @GetMapping("/status")
    public Map<String, Object> status() {
        return floatingWindowService.status();
    }

    /** 手动停止飘窗（删除 Redis key） */
    @PostMapping("/stop")
    public Map<String, Object> stop() {
        return floatingWindowService.stop();
    }

    /**
     * 全局异常处理：把 IllegalArgumentException 转成友好的 JSON。
     * 只处理本 Controller 抛出的参数校验异常。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public Map<String, Object> handleBadRequest(IllegalArgumentException ex) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("error", ex.getMessage());
        error.put("active", false);
        return error;
    }
}
