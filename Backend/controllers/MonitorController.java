package controllers;

import express.Request;
import express.Response;
import services.MonitorService;

public final class MonitorController {
    private MonitorController() {}

    public static void start(Request req, Response res) {
        MonitorService.start(req.conn);
    }

    public static void stop(Request req, Response res) {
        MonitorService.stop(req.conn);
    }
}
