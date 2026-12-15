package cards;

import games.Card;

public final class FallbackCardSource implements CardSource {

    private final CardSource remote;
    private final CardSource local;

    private boolean usingLocal = false;

    public FallbackCardSource() {
        this(new RemoteCardSource(), new LocalCardSource());
    }

    public FallbackCardSource(CardSource remote, CardSource local) {
        this.remote = remote;
        this.local = local;
    }

    @Override
    public String name() {
        if (usingLocal) {
            return local.name();
        }
        return remote.name();
    }

    @Override
    public Card draw() {
        if (!usingLocal) {
            try {
                return remote.draw();
            } catch (RuntimeException e) {
                System.err.println("Внешние карты не работают, беру локальные: " + e.getMessage());
                usingLocal = true;
            }
        }
        return local.draw();
    }

    @Override
    public void reset() {
        usingLocal = false;
        resetSource(remote);
        resetSource(local);
    }

    private static void resetSource(CardSource source) {
        try {
            source.reset();
        } catch (RuntimeException e) {
            System.err.println("Не смог сбросить источник: " + e.getMessage());
        }
    }
}
