package cards;

import games.Card;

/**
 * Сначала внешний источник, при сбое — локальный.
 * <p>
 * {@link #draw()} никогда не бросает исключение: если внешний источник упал,
 * переключаемся на локальную колоду и больше её не покидаем до {@link #reset()}.
 */
public final class FallbackCardSource implements CardSource {

    private final CardSource remote;
    private final CardSource local;

    private boolean usingLocal;

    public FallbackCardSource(CardSource remote, CardSource local) {
        this.remote = remote;
        this.local = local;
    }

    public FallbackCardSource() {
        this(new RemoteCardSource(), new LocalCardSource());
    }

    @Override
    public String name() {
        return usingLocal ? local.name() : remote.name();
    }

    @Override
    public Card draw() {
        if (!usingLocal) {
            try {
                return remote.draw();
            } catch (RuntimeException e) {
                System.err.println("Внешний источник карт недоступен, переключаюсь на локальный: "
                        + e.getMessage());
                usingLocal = true;
            }
        }
        return local.draw();
    }

    @Override
    public void reset() {
        usingLocal = false;
        safeReset(remote);
        safeReset(local);
    }

    private static void safeReset(CardSource source) {
        try {
            source.reset();
        } catch (RuntimeException e) {
            System.err.println("Не удалось сбросить источник карт: " + e.getMessage());
        }
    }
}
