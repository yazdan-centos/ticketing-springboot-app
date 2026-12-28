package org.mapnaom.ticketingspringbootapp.enums;

/**
 * Waiting state of the customer/support chat session. It is separate from the
 * ticket lifecycle status; while either waiting state is active the ticket
 * lifecycle status remains IN_PROGRESS.
 */
public enum ChatWaitingState {
    NONE("بدون انتظار"),
    WAITING_CUSTOMER("در انتظار مشتری"),
    WAITING_SUPPORT("در انتظار پشتیبانی");

    private final String label;

    ChatWaitingState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
