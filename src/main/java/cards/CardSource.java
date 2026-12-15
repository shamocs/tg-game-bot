package cards;

import games.Card;

public interface CardSource {

    String name();

    Card draw();

    void reset();
}
