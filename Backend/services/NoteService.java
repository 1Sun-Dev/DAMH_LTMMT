package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.EndReason;
import entities.Note;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.NoteModel;
import utils.TokenUtil;

/** Lời nhắn: khách để lại khi không chờ được, nhân viên xử lý sau. */
public final class NoteService {
    private NoteService() {}

    public static void create(Session session, String contact, String text) {
        if (session.status != SessionStatus.WAITING) {
            throw new AppError(Errors.NOT_WAITING);
        }

        saveNote(session, contact, text);
        SessionService.close(session, EndReason.NOTE, session.customerName);
        NotifyService.allNotes();
    }

    public static void markDone(String username, String noteId) {
        Agent agent = AgentModel.findByUsername(username);
        Note note = NoteModel.findById(noteId);
        if (note == null || !ViewService.canSee(agent, note.department)) {
            throw new AppError(Errors.NOT_YOUR_NOTE);
        }

        if (note.doneBy == null) {
            note.doneBy = username;
            NoteModel.save();
        }
        NotifyService.allNotes();
    }

    private static void saveNote(Session session, String contact, String text) {
        Note note = new Note();
        note.id = TokenUtil.newId();
        note.sessionId = session.id;
        note.department = session.department;
        note.name = session.customerName;
        note.issue = session.issue;
        note.contact = contact;
        note.text = text;
        note.ts = System.currentTimeMillis();

        NoteModel.add(note);
        NoteModel.save();
    }
}
