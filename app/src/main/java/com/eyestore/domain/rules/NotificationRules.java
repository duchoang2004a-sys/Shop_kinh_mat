package com.eyestore.domain.rules;

import com.eyestore.data.model.NotificationDto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NotificationRules {
    private NotificationRules() {}

    public static int countUnread(List<NotificationDto> items) {
        if (items == null) return 0;
        int count = 0;
        for (NotificationDto n : items) {
            if (n != null && !n.read) count++;
        }
        return count;
    }

    public static String resolveTargetOrderId(NotificationDto item) {
        if (item == null || item.relatedOrderId == null || item.relatedOrderId.isBlank()) {
            return null;
        }
        return item.relatedOrderId.trim();
    }

    public static List<NotificationDto> deduplicate(List<NotificationDto> items) {
        if (items == null) return List.of();
        List<NotificationDto> out = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (NotificationDto n : items) {
            if (n == null) continue;
            String key = (n.type != null ? n.type : "") + "|"
                    + (n.relatedOrderId != null ? n.relatedOrderId : "") + "|"
                    + (n.title != null ? n.title : "") + "|"
                    + (n.body != null ? n.body : "");
            if (seenKeys.add(key)) {
                out.add(n);
            }
        }
        return out;
    }
}
