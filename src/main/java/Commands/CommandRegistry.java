package Commands;

import Bot.Database;
import BotServices.GameService;
import BotServices.SessionManager;

import java.util.Collection;
import java.util.HashMap;

public class CommandRegistry {
    private final HashMap<String, Command> commands = new HashMap<>();

    public CommandRegistry(SessionManager sessions, GameService gameService, Database database) {
        registerCommand(new HelpCommand(this));
        registerCommand(new AuthorsCommand());
        registerCommand(new AboutCommand());
        registerCommand(new PlayCommand(sessions, gameService));
        registerCommand(new StatsCommand(database));
    }

    public void registerCommand(Command command) {
        commands.put(command.getName(), command);
    }

    public Command getCommand(String name) {
        return commands.get(name);
    }

    public Collection<Command> getAll() {
        return commands.values();
    }
}