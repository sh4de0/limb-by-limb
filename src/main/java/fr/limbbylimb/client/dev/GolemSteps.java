package fr.limbbylimb.client.dev;

import fr.limbbylimb.client.KeyBindings;
import fr.limbbylimb.client.dev.DevAutoTest.Step;
import fr.limbbylimb.client.grab.GrabClient;
import fr.limbbylimb.client.limb.LimbPresence;
import fr.limbbylimb.grab.TearTimes;
import fr.limbbylimb.limb.BodyKind;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.limb.SeveredLimb;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

//? if >=26.1 {
/*import fr.limbbylimb.client.grab.mc26.LimbWheelScreen;
*///?} else {
import fr.limbbylimb.client.grab.mc1.LimbWheelScreen;
//?}

/**
 * The automatic test of the iron golem, run only from one of its own steps ({@code FROM=golem...}): its wounds, how it stands without
 * a leg or both; then climbs with the real key, an arm, a leg and the head torn off, filmed from beside it as it staggers.
 */
final class GolemSteps {

    private static final double X = 420.5;
    private static final double Y = -60.0;
    private static final double Z = 80.5;
    private static final String TAG = "limbbylimb_golem";
    private static final TearTimes TIMES = TearTimes.of(BodyKind.IRON);

    /** The camera keeps this place by the golem: which way round from its back (degrees, its right first), how far, how high, looking how high. */
    private record Follow(double bearing, double distance, double height, double lookAt) {}

    private static Follow follow = new Follow(90.0, 4.5, 1.8, 1.5);
    private static double wholeSpeed;
    private static float healthBefore;

    private GolemSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("golem", 40, () -> {
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f 0 0", X, Y, Z - 5.0));
        }));
        wounds(steps, mc);
        climb(steps, mc, "arm", Limb.RIGHT_ARM);
        climb(steps, mc, "leg", Limb.LEFT_LEG);
        climb(steps, mc, "head", Limb.HEAD);
        steps.add(new Step("golem-corpse", 6, () -> look(20.0, 5.5, 2.2, 0.7)));
        for (int i = 0; i < 5; i++) {
            String name = "golem-corpse-" + i;
            steps.add(new Step(name, i < 3 ? 7 : 40, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("golem-end", 5, () -> {
            DevAutoTest.watch(() -> {});
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        return steps;
    }

    // --- Standing, wounded ---

    private static void wounds(List<Step> steps, Minecraft mc) {
        steps.add(new Step("golem-wounds", 20, () -> {
            clear(mc);
            summon(mc, "NoAI:1b,");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevAutoTest.watch(() -> film(mc));
            look(200.0, 4.0, 1.7, 1.4);
        }));
        steps.add(new Step("golem-whole-shot", 2, () -> DevAutoTest.shot(mc, "golem-whole")));
        steps.add(new Step("golem-tear", 4, () -> {
            wholeSpeed = golem(mc) == null ? 0.0 : golem(mc).getAttributeValue(Attributes.MOVEMENT_SPEED);
            limb(mc, "right_arm");
        }));
        steps.add(new Step("golem-tear-shot", 30, () -> DevAutoTest.shot(mc, "golem-tear")));
        shot(steps, mc, "golem-stump-front", new Follow(150.0, 1.7, 2.1, 1.75));
        shot(steps, mc, "golem-stump-side", new Follow(95.0, 1.8, 1.3, 1.75));
        shot(steps, mc, "golem-stump-under", new Follow(70.0, 1.6, 0.8, 1.75));
        steps.add(new Step("golem-severed", 3, () -> {
            SeveredLimb arm = severed(mc, Limb.RIGHT_ARM);
            if (arm == null) DevAutoTest.fail("no severed golem arm");
            else DevAutoTest.watch(() -> DevCamera.lookAt(arm.position().add(1.0, 1.0, -1.4), arm.position()));
        }));
        steps.add(new Step("golem-severed-shot", 0, () -> DevAutoTest.shot(mc, "golem-severed")));
        steps.add(new Step("golem-one-leg", 25, () -> {
            DevAutoTest.watch(() -> film(mc));
            limb(mc, "left_leg");
        }));
        shot(steps, mc, "golem-one-leg-front", new Follow(200.0, 3.6, 1.2, 1.2));
        shot(steps, mc, "golem-hip", new Follow(235.0, 1.8, 0.4, 0.8));
        steps.add(new Step("golem-headless", 2, () -> {
            // On this client only: it would die of it.
            if (golem(mc) != null) LimbPresence.set(golem(mc).getUUID(), EnumSet.of(Limb.RIGHT_ARM, Limb.LEFT_LEG, Limb.HEAD));
        }));
        shot(steps, mc, "golem-neck", new Follow(150.0, 1.5, 2.9, 2.0));
        shot(steps, mc, "golem-neck-back", new Follow(20.0, 1.7, 2.8, 2.0));
        steps.add(new Step("golem-legless", 25, () -> {
            DevGame.command(mc, "limb @e[tag=" + TAG + "] all restore");
            limb(mc, "left_leg");
            limb(mc, "right_leg");
        }));
        steps.add(new Step("golem-legless-check", 0, () -> {
            double speed = golem(mc) == null ? 0.0 : golem(mc).getAttributeValue(Attributes.MOVEMENT_SPEED);
            DevAutoTest.log(format("golem speed without legs: %.4f (whole %.4f)", speed, wholeSpeed));
        }));
        shot(steps, mc, "golem-legless-front", new Follow(215.0, 4.0, 1.4, 0.8));
        shot(steps, mc, "golem-legless-side", new Follow(90.0, 4.0, 0.9, 0.8));
        steps.add(new Step("golem-armless", 25, () -> {
            limb(mc, "left_arm");
            limb(mc, "right_arm");
        }));
        shot(steps, mc, "golem-armless", new Follow(215.0, 3.6, 1.2, 0.8));
    }

    // --- Climbed on ---

    private static void climb(List<Step> steps, Minecraft mc, String name, Limb limb) {
        String step = "golem-" + name;
        steps.add(new Step(step + "-clear", 25, () -> {
            DevAutoTest.watch(() -> {});
            clear(mc);
        }));
        steps.add(new Step(step + "-climb", 10, () -> {
            summon(mc, "");
            // Behind it, but for the head: before it, to go round it.
            boolean front = limb == Limb.HEAD;
            DevGame.command(mc, format("tp @s %.2f %.2f %.2f %d 0", X + (front ? 0.5 : 0.2), Y, front ? Z + 1.6 : Z - 1.6, front ? 180 : 0));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }));
        steps.add(new Step(step + "-grab", 0, () -> {
            healthBefore = mc.player.getHealth();
            if (golem(mc) != null) DevAutoTest.log(format("%.2f blocks from the golem's middle", mc.player.distanceTo(golem(mc))));
            DevAutoTest.press(KeyBindings.GRAB);
            DevAutoTest.waitUntil("the golem climbed on", 40, () -> GrabClient.timing(mc.player) != null);
        }));
        steps.add(new Step(step + "-leap", 4, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            DevAutoTest.watch(() -> film(mc));
            look(75.0, 4.5, 1.9, 1.5);
        }));
        steps.add(new Step(step + "-leap-shot", 12, () -> DevAutoTest.shot(mc, step + "-leap")));
        if (limb == Limb.RIGHT_ARM) {
            shot(steps, mc, step + "-held-side", new Follow(80.0, 3.8, 1.9, 1.6));
            shot(steps, mc, step + "-held-back", new Follow(15.0, 3.4, 2.5, 1.7));
            shot(steps, mc, step + "-held-front", new Follow(150.0, 3.6, 2.4, 1.9));
            eyes(steps, mc, step + "-held-eyes");
            steps.add(new Step(step + "-wheel", 3, () -> DevAutoTest.press(mc.options.keyUse)));
            steps.add(new Step(step + "-wheel-hover", 2, () -> {
                if (DevGame.screen(mc) instanceof LimbWheelScreen wheel) wheel.wheel().forceHover(limb);
                else DevAutoTest.fail("the use button did not open the limb wheel");
            }));
            steps.add(new Step(step + "-wheel-shot", 0, () -> DevAutoTest.shot(mc, step + "-wheel")));
            steps.add(new Step(step + "-tear", 6, () -> {
                if (DevGame.screen(mc) instanceof LimbWheelScreen wheel) wheel.confirm(limb);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }));
        } else {
            steps.add(new Step(step + "-tear", 6, () -> GrabClient.tear(limb)));
        }
        Follow view = limb == Limb.LEFT_LEG ? new Follow(-60.0, 3.6, 1.4, 1.1) : new Follow(65.0, 3.4, 2.3, 1.8);
        steps.add(new Step(step + "-tear-shot", 0, () -> {
            follow = view;
            DevAutoTest.shot(mc, step + "-tear");
        }));
        tearShot(steps, mc, step + "-tension", 24, CameraType.THIRD_PERSON_BACK);
        tearShot(steps, mc, step + "-tension-eyes", 28, CameraType.FIRST_PERSON);
        tearShot(steps, mc, step + "-open", TIMES.snap(limb) - 6, CameraType.THIRD_PERSON_BACK);
        tearShot(steps, mc, step + "-snap", TIMES.snap(limb) + 3, CameraType.THIRD_PERSON_BACK);
        steps.add(new Step(step + "-torn-check", 0, () -> DevAutoTest.waitUntil("the golem's " + limb.id() + " torn off", 20,
                () -> golem(mc) == null || !LimbPresence.isPresent(golem(mc), limb))));
        if (limb == Limb.HEAD) {
            tearShot(steps, mc, step + "-up", TIMES.headThrow() - 3, CameraType.THIRD_PERSON_BACK);
            steps.add(new Step(step + "-dead", 0, () -> DevAutoTest.waitUntil("the golem dead without its head", 60, () -> golem(mc) == null || golem(mc).isDeadOrDying())));
            return;
        }
        steps.add(new Step(step + "-thrown", 6, () -> DevAutoTest.waitUntil("the climber thrown off", 160, () -> GrabClient.timing(mc.player) == null)));
        steps.add(new Step(step + "-thrown-shot", 25, () -> DevAutoTest.shot(mc, step + "-thrown")));
        steps.add(new Step(step + "-thrown-check", 0, () -> {
            DevAutoTest.log(format("%.2f blocks from the golem, health %.1f of %.1f", mc.player.distanceTo(golem(mc)), mc.player.getHealth(), healthBefore));
            if (mc.player.isPassenger()) DevAutoTest.fail("still on the golem");
        }));
    }

    /** {@code name}, {@code ticks} after the tear was asked for. */
    private static void tearShot(List<Step> steps, Minecraft mc, String name, int ticks, CameraType camera) {
        steps.add(new Step(name + "-wait", 0, () -> {
            mc.options.setCameraType(camera);
            DevAutoTest.waitUntil(name, 80, () -> {
                GrabClient.Timing timing = GrabClient.timing(mc.player);
                return timing == null || timing.sinceTear() >= ticks;
            });
        }));
        steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
    }

    private static void eyes(List<Step> steps, Minecraft mc, String name) {
        steps.add(new Step(name + "-view", 2, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
    }

    private static void shot(List<Step> steps, Minecraft mc, String name, Follow from) {
        steps.add(new Step(name + "-view", 2, () -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            follow = from;
        }));
        steps.add(new Step(name, 0, () -> DevAutoTest.shot(mc, name)));
    }

    private static void look(double bearing, double distance, double height, double lookAt) {
        follow = new Follow(bearing, distance, height, lookAt);
    }

    private static void film(Minecraft mc) {
        IronGolem golem = golem(mc);
        if (golem == null) return;
        double angle = Math.toRadians(golem.getYRot() + follow.bearing());
        Vec3 at = golem.position();
        DevCamera.lookAt(at.add(-Math.sin(angle) * follow.distance(), follow.height(), -Math.cos(angle) * follow.distance()), at.add(0.0, follow.lookAt(), 0.0));
    }

    private static void clear(Minecraft mc) {
        DevGame.command(mc, "kill @e[tag=" + TAG + "]");
        DevGame.command(mc, "kill @e[type=limbbylimb:severed_limb]");
        DevGame.command(mc, "kill @e[type=minecraft:item]");
    }

    private static void summon(Minecraft mc, String data) {
        DevGame.command(mc, format("summon minecraft:iron_golem %.2f %.2f %.2f {%sPersistenceRequired:1b,Silent:1b,Rotation:[0f,0f],Tags:[\"%s\"]}", X, Y, Z, data, TAG));
    }

    private static void limb(Minecraft mc, String limb) {
        DevGame.command(mc, "limb @e[tag=" + TAG + "] " + limb + " remove");
    }

    /** The golem of the moment: the latest. */
    @Nullable
    private static IronGolem golem(Minecraft mc) {
        IronGolem latest = null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof IronGolem golem && !(latest != null && latest.getId() > golem.getId())) latest = golem;
        }
        return latest;
    }

    @Nullable
    private static SeveredLimb severed(Minecraft mc, Limb limb) {
        LivingEntity golem = golem(mc);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (golem != null && entity instanceof SeveredLimb severed && severed.limb() == limb && severed.owner().equals(golem.getUUID())) return severed;
        }
        return null;
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
