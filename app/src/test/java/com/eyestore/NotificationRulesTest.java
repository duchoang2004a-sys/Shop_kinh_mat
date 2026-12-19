package com.eyestore;

import com.eyestore.data.model.NotificationDto;
import com.eyestore.domain.rules.NotificationRules;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class NotificationRulesTest {

    @Test
    public void countsUnreadDeduplicatesAndResolvesOrderTarget() {
        NotificationDto n1 = noti("1", "ORDER_APPROVED", "ord1", "Duyệt đơn", "Đơn đã duyệt", false);
        NotificationDto n2 = noti("2", "ORDER_APPROVED", "ord1", "Duyệt đơn", "Đơn đã duyệt", false);
        NotificationDto n3 = noti("3", "SYSTEM", null, "Chào mừng", "Xin chào", true);

        List<NotificationDto> deduped = NotificationRules.deduplicate(List.of(n1, n2, n3));
        assertEquals(2, deduped.size());
        assertEquals(1, NotificationRules.countUnread(deduped));
        assertEquals("ord1", NotificationRules.resolveTargetOrderId(n1));
        assertNull(NotificationRules.resolveTargetOrderId(n3));
    }

    private NotificationDto noti(String id, String type, String orderId, String title, String body, boolean read) {
        NotificationDto n = new NotificationDto();
        n.id = id;
        n.type = type;
        n.relatedOrderId = orderId;
        n.title = title;
        n.body = body;
        n.read = read;
        return n;
    }
}
