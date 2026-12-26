package org.mapnaom.ticketingspringbootapp.notification;

public final class NotificationChannel {
    public static final String ENDPOINT = "/api/ws";
    public static final String USER_DESTINATION_PREFIX = "/user";
    public static final String BROKER_PREFIX = "/queue";
    public static final String TICKET_REPLIES_QUEUE = BROKER_PREFIX + "/ticket-replies";
    public static final String TICKET_REPLIES_SUBSCRIPTION = USER_DESTINATION_PREFIX + TICKET_REPLIES_QUEUE;

    private NotificationChannel() {}
}
