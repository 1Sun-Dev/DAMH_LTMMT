package controllers;

import express.Request;
import express.Response;
import services.ShiftService;

public final class ShiftController {
    private ShiftController() {}

    public static void setPaused(Request req, Response res) {
        boolean paused = req.bool("paused");
        ShiftService.setPaused(req.user, paused);
    }
}
