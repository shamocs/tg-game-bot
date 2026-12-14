package cards;

import games.Card;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FallbackCardSourceTest {

    private static final Card REMOTE_CARD = new Card("A", "♠️", 11);

    @Test
    void usesRemoteWhileItWorks() {
        FakeClient client = new FakeClient();
        CardSource source = new FallbackCardSource(new RemoteCardSource(client), new LocalCardSource());

        assertEquals("внешняя", source.name());
        assertEquals(REMOTE_CARD, source.draw());
        assertEquals(REMOTE_CARD, source.draw());
        assertEquals("внешняя", source.name());
    }

    @Test
    void switchesToLocalWhenRemoteFails() {
        FakeClient client = new FakeClient();
        client.failing = true;
        CardSource source = new FallbackCardSource(new RemoteCardSource(client), new LocalCardSource());

        Card first = source.draw();
        assertNotNull(first, "даже без сети должна прийти карта");
        assertEquals("локальная", source.name());

        Card second = source.draw();
        assertNotNull(second);
        assertEquals("локальная", source.name());
    }

    @Test
    void triesRemoteAgainAfterReset() {
        FakeClient client = new FakeClient();
        client.failing = true;
        CardSource source = new FallbackCardSource(new RemoteCardSource(client), new LocalCardSource());

        source.draw();
        assertEquals("локальная", source.name());

        client.failing = false;
        source.reset();

        assertEquals("внешняя", source.name());
        assertEquals(REMOTE_CARD, source.draw());
    }

    @Test
    void localSourceKeepsDealingWhenDeckRunsOut() {
        LocalCardSource source = new LocalCardSource();
        for (int i = 0; i < 200; i++) {
            assertNotNull(source.draw(), "карта #" + i);
        }
    }

    /** Фейковый клиент: сеть не нужна. */
    private static final class FakeClient implements DeckOfCardsClient {
        boolean failing;

        @Override
        public Card drawRemote() {
            if (failing) {
                throw new IllegalStateException("нет сети");
            }
            return REMOTE_CARD;
        }
    }
}
