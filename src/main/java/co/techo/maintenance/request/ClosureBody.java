package co.techo.maintenance.request;

import co.techo.maintenance.web.Input;

public record ClosureBody(String closingNotes) {

    private static final int MAX_NOTES = 2000;

    String notes() {
        Input input = new Input();
        String notes = input.text("closingNotes", closingNotes, MAX_NOTES);
        input.verify();
        return notes;
    }
}
