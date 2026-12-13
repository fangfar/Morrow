package cn.courselens;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class AiTurnTest {
    private static final String COURSE = "1|1|2|合成课程|A101|1-8";
    private static final TimetableSnapshot TABLE =
            new TimetableSnapshot("table", COURSE, "2026-08-31", "", ClassTimes.DEFAULT.encode());

    private AiTurn turn(JSONArray history) throws Exception {
        return new AiTurn(new AiTurn.Baseline(TABLE, "[]"), 1, history, "请检查安排");
    }

    @Test public void requestKeepsOnlyRecentHistoryAndNeverAppendsToTheSavedConversation() throws Exception {
        JSONArray history = new JSONArray();
        for (int i = 0; i < 36; i++) history.put(new JSONObject().put("role", "user").put("content", "消息" + i));
        AiTurn turn = turn(history);
        history.getJSONObject(4).put("content", "后来编辑");
        turn.attach(new JSONArray().put(new JSONObject().put("kind", "text")));
        AiTurn.Reply reply = turn.execute(new JSONObject(), messages -> {
            assertEquals(33, messages.length());
            assertEquals("消息4", messages.getJSONObject(0).getString("content"));
            assertEquals("请检查安排", messages.getJSONObject(32).getString("content"));
            assertEquals(1, messages.getJSONObject(32).getJSONArray("attachments").length());
            return new JSONObject().put("reply", " 好的 ").put("reasoning_content", "说明");
        });
        assertEquals(36, turn.userIndex);
        assertEquals(36, history.length());
        assertEquals("好的", reply.historyText());
        assertEquals("说明", reply.reasoning());
        assertNull(reply.plan());
    }

    @Test public void invalidSuggestionGetsOneCorrectionWithTheSameTimetable() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        JSONArray history = new JSONArray();
        AiTurn.Reply reply = turn(history).execute(new JSONObject(), messages -> {
            if (calls.incrementAndGet() == 1) {
                return new JSONObject("{reply:'删除',operation:{type:delete_course,index:8}}");
            }
            assertEquals(3, messages.length());
            assertEquals("assistant", messages.getJSONObject(1).getString("role"));
            assertEquals("system", messages.getJSONObject(2).getString("role"));
            return new JSONObject("{reply:'请确认',operation:{type:delete_course,index:1}}");
        });
        assertEquals(2, calls.get());
        assertEquals(0, history.length());
        assertEquals("", reply.plan().courses);
        assertEquals(COURSE, TABLE.courses());
        assertTrue(reply.historyText().contains("尚未执行"));
        assertTrue(reply.displayText(false).contains("尚未确认"));
        assertTrue(reply.displayText(true).contains("核对操作"));
    }

    @Test public void repeatedInvalidRepliesNeverProduceAnAction() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        AiTurn.Reply reply = turn(new JSONArray()).execute(new JSONObject(), messages -> {
            assertTrue(attempts.incrementAndGet() <= 2);
            return new JSONObject("{reply:'添加',operation:{type:add_exam,value:{name:'测验',date:'2026-02-30'}}}");
        });
        assertEquals(2, attempts.get());
        assertNull(reply.plan());
        assertTrue(reply.content().contains("请补充"));
    }

    @Test public void canceledRequestsCannotReturnAnActionOrRetry() throws Exception {
        AiTurn pending = turn(new JSONArray());
        pending.call.cancel();
        assertThrows(IOException.class, () -> pending.execute(new JSONObject(), messages -> {
            fail("A stopped request reached the provider");
            return null;
        }));
        AiTurn running = turn(new JSONArray());
        AtomicInteger calls = new AtomicInteger();
        assertThrows(IOException.class, () -> running.execute(new JSONObject(), messages -> {
            calls.incrementAndGet();
            running.call.cancel();
            return new JSONObject("{reply:'已收到',operation:{type:delete_course,index:1}}");
        }));
        assertEquals(1, calls.get());
    }

    @Test public void networkFailuresAreNotSentAgainAsInvalidModelResponses() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        assertThrows(IOException.class, () -> turn(new JSONArray()).execute(new JSONObject(), messages -> {
            attempts.incrementAndGet();
            throw new IOException("offline");
        }));
        assertEquals(1, attempts.get());
    }

    @Test public void phonePermissionAndNormalOperationsHaveDistinctConfirmationRules() throws Exception {
        AiTurn.Reply permission = turn(new JSONArray()).execute(new JSONObject(), messages ->
                new JSONObject("{reply:'需要授权',operation:{type:request_phone_access,value:{source:calendar}}}"));
        assertTrue(permission.operation("request_phone_access"));
        assertEquals("需要授权", permission.historyText());
        AiTurn.Reply navigation = turn(new JSONArray()).execute(new JSONObject(), messages ->
                new JSONObject("{reply:'打开',operation:{type:open_page,value:{page:tasks}}}"));
        assertTrue(navigation.operation("open_page"));
        assertTrue(navigation.historyText().contains("尚未执行"));
    }
}
