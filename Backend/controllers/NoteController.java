package controllers;

import constants.Errors;
import constants.Limits;
import entities.Session;
import express.Request;
import express.Response;
import services.NoteService;
import services.SessionService;

public final class NoteController {
    private NoteController() {}

    public static void create(Request req, Response res) {
        String contact = Input.line(req, "contact", Limits.NOTE_CONTACT, Errors.NOTE_INVALID);
        String text = Input.paragraph(req, "text", Limits.NOTE_TEXT, Errors.NOTE_INVALID);
        String sessionId = Input.id(req, "sessionId");
        Session session = SessionService.findForUser(req.user, sessionId);
        NoteService.create(session, contact, text);
        res.send("note_saved");
    }

    public static void markDone(Request req, Response res) {
        String noteId = Input.id(req, "noteId");
        NoteService.markDone(req.user.id, noteId);
    }
}
