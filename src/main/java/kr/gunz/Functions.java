package kr.gunz;

import java.lang.reflect.Method;
import org.bukkit.Bukkit;

/** Use Paper's own command source, with feedback suppressed only for Gunz calls. */
final class Functions {
    private final Object server,commands;
    private final Method source,silent,run;
    Functions() throws ReflectiveOperationException {
        var craft=Bukkit.getServer();
        server=craft.getClass().getMethod("getServer").invoke(craft);
        commands=server.getClass().getMethod("getCommands").invoke(server);
        source=server.getClass().getMethod("createCommandSourceStack");
        silent=source.getReturnType().getMethod("withSuppressedOutput");
        run=commands.getClass().getMethod("performPrefixedCommand",source.getReturnType(),String.class);
    }
    void execute(String command) {
        try {
            run.invoke(commands,silent.invoke(source.invoke(server)),command);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Gunz function: "+command,error);
        }
    }
}
