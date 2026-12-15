package commands;

import bot.Database;
import botservices.GameService;
import botservices.RoomService;
import botservices.SessionManager;

import java.util.Collection;
import java.util.HashMap;

public class CommandRegistry {
    private final HashMap<String, Command> commands = new HashMap<>();

    public CommandRegistry(SessionManager sessions, GameService gameService, Database database) {
        this(sessions, gameService, database, new RoomService(
                new rooms.RoomManager(), gameService, sessions, database));
    }

    public CommandRegistry(SessionManager sessions, GameService gameService, Database database,
                           RoomService roomService) {
        registerCommand(new HelpCommand(this));
        registerCommand(new AuthorsCommand());
        registerCommand(new AboutCommand());
        registerCommand(new PlayCommand(sessions, gameService));
        registerCommand(new StatsCommand(database));
        registerCommand(new TopCommand(database));
        registerCommand(new HintCommand(sessions));
        registerCommand(new CreateRoomCommand(roomService));
        registerCommand(new JoinRoomCommand(roomService));
        registerCommand(new BeginRoomCommand(roomService));
        registerCommand(new RoomInfoCommand(roomService));
        registerCommand(new LeaveRoomCommand(roomService));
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
