package fr.limbbylimb.client.dev;

import fr.limbbylimb.client.ClientConfig;
import fr.limbbylimb.client.KeyBindings;
import fr.limbbylimb.client.dev.DevAutoTest.Step;
import fr.limbbylimb.client.gore.Blood;
import fr.limbbylimb.client.gore.SplitRemains;
import fr.limbbylimb.client.grab.GrabClient;
import fr.limbbylimb.grab.GrabTuning;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//? if >=26.1 {
/*import fr.limbbylimb.client.dev.mc26.TestMannequin;
import fr.limbbylimb.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.limbbylimb.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * The split in half filmed every other tick, to judge its motion: only with the environment variable
 * {@code LIMBBYLIMB_AUTOTEST_SPLIT_FILM}, a list of {@code body/view} (and
 * {@code LIMBBYLIMB_AUTOTEST_FROM=film}). Bodies: {@code zombie}, {@code maimed}, {@code armoured},
 * {@code skeleton}, {@code vindicator}, {@code piglin}, {@code enderman}, {@code mannequin} (26.x), with
 * {@code -bloodless} for gore off. Views: {@code front}, {@code back}, {@code side}, {@code first} (the
 * grabber's own). Screenshots {@code film-<body>-<view>-<tick>}, then the halves on the ground from
 * every side and close up, {@code film-<body>-<view>-laid-*}.
 */
final class SplitFilm {

    private static final String FILMS = System.getenv().getOrDefault("LIMBBYLIMB_AUTOTEST_SPLIT_FILM", "");
    private static final int EVERY_TICKS = 2;
    private static final double X = 280.5;
    private static final double Y = -60.0;
    private static final double Z = 100.5;
    private static final Vec3 MIDDLE = new Vec3(X, Y + 1.0, Z + 1.5);
    private static final String TAG = "limbbylimb_split_film";
    private static final String BLOODLESS = "-bloodless";

    private static int filmed;

    private SplitFilm() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        if (FILMS.isEmpty()) return steps;
        steps.add(new Step("film", 40, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
        }));
        // High up: shade against the sun, without darkening the ground.
        steps.add(new Step("film-shade", 40, () ->
                DevGame.command(mc, format("fill %d -52 %d %d -52 %d minecraft:smooth_stone", (int) X - 5, (int) Z - 4, (int) X + 5, (int) Z + 6))));
        for (String film : FILMS.split(",")) film(steps, mc, film.substring(0, film.indexOf('/')), film.substring(film.indexOf('/') + 1));
        steps.add(new Step("film-end", 5, () -> {
            ClientConfig.setGore(true);
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    private static void film(List<Step> steps, Minecraft mc, String body, String view) {
        String name = "film-" + body + "-" + view;
        steps.add(new Step(name + "-summon", 25, () -> {
            SplitRemains.clear();
            Blood.clear();
            ClientConfig.setGore(!body.endsWith(BLOODLESS));
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 15", X, Y, Z));
            summon(mc, body.replace(BLOODLESS, ""));
        }));
        steps.add(new Step(name + "-hold", 0, () -> {
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the " + body + " held", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(name + "-place", 25, () -> {
            if (view.equals("first")) return;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevCamera.lookAt(switch (view) {
                case "front" -> new Vec3(X - 0.75, Y + 2.45, Z + 0.2);
                case "side" -> new Vec3(X + 2.9, Y + 1.6, Z + 1.5);
                default -> new Vec3(X + 0.9, Y + 2.0, Z + 4.4);
            }, MIDDLE);
        }));
        steps.add(new Step(name + "-split", 0, () -> {
            filmed = -1;
            GrabClient.split();
            DevAutoTest.watch(() -> frame(mc, name));
            DevAutoTest.waitUntil("the " + body + " split and let go", 160, () -> filmed >= 0 && GrabClient.timing(mc.player) == null);
        }));
        steps.add(new Step(name + "-over", 0, () -> DevAutoTest.watch(() -> {})));
        look(steps, mc, name + "-laid-above", new Vec3(X, Y + 3.6, Z + 0.6));
        look(steps, mc, name + "-laid-behind", new Vec3(X - 0.4, Y + 1.5, Z + 4.4));
        look(steps, mc, name + "-laid-east", new Vec3(X + 0.15, Y + 0.8, Z + 0.7));
        look(steps, mc, name + "-laid-west", new Vec3(X - 0.15, Y + 0.8, Z + 0.7));
        look(steps, mc, name + "-laid-hip-east", new Vec3(X + 0.2, Y + 1.0, Z + 0.6));
        look(steps, mc, name + "-laid-hip-west", new Vec3(X - 0.2, Y + 1.0, Z + 0.6));
        look(steps, mc, name + "-laid-hip-back-east", new Vec3(X + 0.2, Y + 0.9, Z + 2.4));
        look(steps, mc, name + "-laid-hip-back-west", new Vec3(X - 0.2, Y + 0.9, Z + 2.4));
        steps.add(new Step(name + "-clear", 3, () -> {
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=minecraft:item]");
            DevGame.command(mc, "clear @s");
            DevGame.command(mc, "kill @e[type=limbbylimb:severed_limb]");
        }));
    }

    private static void look(List<Step> steps, Minecraft mc, String name, Vec3 from) {
        steps.add(new Step(name, 3, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            double reach = name.contains("hip") ? 0.8 : 1.0;
            DevCamera.lookAt(from, name.endsWith("east") ? new Vec3(X + reach, Y + 0.1, Z + 1.5)
                    : name.endsWith("west") ? new Vec3(X - reach, Y + 0.1, Z + 1.5) : new Vec3(X, Y + 0.1, Z + 1.5));
        }));
        steps.add(new Step(name + "-shot", 0, () -> DevAutoTest.shot(mc, name)));
    }

    /** One tick of the film: what was drawn during the last one. */
    private static void frame(Minecraft mc, String name) {
        GrabClient.Timing timing = GrabClient.timing(mc.player);
        if (timing == null || Float.isNaN(timing.sinceSplit())) return;
        int tick = Math.round(timing.sinceSplit());
        if (tick <= filmed || tick % EVERY_TICKS != 0 || tick > GrabTuning.SPLIT_KILL_TICK) return;
        filmed = tick;
        DevAutoTest.shot(mc, format("%s-%03d", name, tick));
    }

    private static void summon(Minecraft mc, String body) {
        String nbt = "{NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f],Tags:[\"" + TAG + "\"]}";
        String target = "@e[tag=" + TAG + ",limit=1,sort=nearest]";
        double z = Z + 1.15;
        switch (body) {
            //? if >=26.1 {
            /*case "mannequin" -> TestMannequin.summon(mc, X, Y, z, TAG);
            *///?}
            case "maimed", "armoured" -> {
                DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f %s", X, Y, z, nbt.replace("{", "{IsBaby:0b,")));
                if (body.equals("maimed")) {
                    DevGame.command(mc, "limb " + target + " right_arm remove");
                    DevGame.command(mc, "limb " + target + " left_leg remove");
                } else {
                    DevGame.command(mc, "item replace entity " + target + " armor.head with minecraft:iron_helmet");
                    DevGame.command(mc, "item replace entity " + target + " armor.chest with minecraft:iron_chestplate");
                    DevGame.command(mc, "item replace entity " + target + " armor.legs with minecraft:iron_leggings");
                    DevGame.command(mc, "item replace entity " + target + " armor.feet with minecraft:iron_boots");
                }
            }
            case "zombie" -> DevGame.command(mc, format("summon minecraft:zombie %.2f %.2f %.2f %s", X, Y, z, nbt.replace("{", "{IsBaby:0b,")));
            default -> DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f %s", body, X, Y, z, nbt));
        }
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
