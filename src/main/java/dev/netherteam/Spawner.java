package dev.netherteam;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Spawner {
    private record Member(String name, String kit) {}

    private static final List<Member> TEAM = List.of(
            new Member("Clownpierce", "clown"),
            new Member("TorrianTheTitan", "TorrianTheTitan"),
            new Member("EmberRat", "EmberRat"),
            new Member("4blaze", "4blaze"),
            new Member("FerreMC", "FerreMC"),
            new Member("Shoebilly_", "Shoebilly_"));

    private static final int SPAWN_GAP = 4;    // ticks entre um bot e outro
    private static final int KIT_DELAY = 10;   // espera o bot entrar no mundo
    private static final int TIMEOUT = 100;

    private static final class Job {
        final CommandSourceStack source;
        final Member member;
        final Vec3 pos;
        int wait;
        int age;
        boolean spawned;

        Job(CommandSourceStack source, Member member, Vec3 pos, int wait) {
            this.source = source;
            this.member = member;
            this.pos = pos;
            this.wait = wait;
        }
    }

    private static final List<Job> JOBS = new ArrayList<>();

    public static int spawnTeam(CommandSourceStack source) {
        return queue(source, TEAM);
    }

    public static int spawnArmy(CommandSourceStack source, int amount) {
        List<Member> army = new ArrayList<>();
        for (int i = 1; army.size() < amount; i++) {
            String name = "NetherArmy_" + i;
            if (!isOnline(source, name) && JOBS.stream().noneMatch(j -> j.member.name().equals(name))) {
                army.add(new Member(name, "clown2"));
            }
        }
        return queue(source, army);
    }

    private static int queue(CommandSourceStack source, List<Member> members) {
        if (source.getServer().getCommands().getDispatcher().getRoot().getChild("vexbot") == null) {
            source.sendFailure(Component.literal("VexBot não encontrado."));
            return 0;
        }
        Vec3 origin = source.getPosition();
        int queued = 0;
        for (Member member : members) {
            if (isOnline(source, member.name())
                    || JOBS.stream().anyMatch(j -> j.member.name().equals(member.name()))) {
                source.sendFailure(Component.literal(member.name() + " já está no mundo ou na fila."));
                continue;
            }
            // grade de 6 colunas, 2 blocos entre bots, a partir de 2 blocos de você
            Vec3 pos = origin.add((queued % 6) * 2 - 5, 0, 2 + (queued / 6) * 2);
            JOBS.add(new Job(source, member, pos, queued * SPAWN_GAP));
            queued++;
        }
        int total = queued;
        source.sendSuccess(() -> Component.literal("Invocando " + total + " bots..."), true);
        return total;
    }

    static void tick() {
        for (Job job : new ArrayList<>(JOBS)) {
            if (job.wait-- > 0) continue;
            String name = job.member.name();
            try {
                if (!job.spawned) {
                    run(job.source, KitManager.spawnCommand()
                            .replace("{name}", name)
                            .replace("{x}", num(job.pos.x))
                            .replace("{y}", num(job.pos.y))
                            .replace("{z}", num(job.pos.z)));
                    job.spawned = true;
                    job.wait = KIT_DELAY;
                } else if (isOnline(job.source, name)) {
                    for (String command : KitManager.load(job.member.kit())) {
                        run(job.source, command.replace("{name}", name));
                    }
                    JOBS.remove(job);
                } else if (++job.age > TIMEOUT) {
                    throw new IllegalStateException("o bot não apareceu");
                }
            } catch (Exception e) {
                job.source.sendFailure(Component.literal(name + ": " + e.getMessage()));
                JOBS.remove(job);
            }
        }
    }

    private static void run(CommandSourceStack source, String command) throws CommandSyntaxException {
        source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    private static boolean isOnline(CommandSourceStack source, String name) {
        return source.getServer().getPlayerList().getPlayerByName(name) != null;
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static void clear() {
        JOBS.clear();
    }
}
