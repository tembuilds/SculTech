package dev.scultech.client.logistics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.ability.Glow;
import dev.scultech.logistics.NodeSigns;
import dev.scultech.logistics.NodeSigns.Shown;
import dev.scultech.logistics.NodeSigns.Spot;
import dev.scultech.logistics.NodeSigns.View;
import dev.scultech.logistics.NodeSigns.Wave;
import dev.scultech.logistics.NodeSurface;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.VibrationParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.PositionSourceType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;

/** The channels, for whoever holds a resonator: a thin laser from node to node, the names above. And the small waves that run while something moves. */
public final class ResonatorView {
    private static final int NAMES = 24, NAME_RANGE = 32;
    /** Between two lines, and from the surface to the lines. */
    private static final double BESIDE = 0.14, ABOVE = 0.2;
    private static final ContextKey<Drawn> KEY = new ContextKey<>(SculTech.id("resonator_view"));

    /** Between two spots of the view. beside: how many lines from the middle, at each end. */
    private record Line(int from, int to, float besideFrom, float besideTo, int colour) {}
    private record Beam(Vec3 from, Vec3 to, int colour) {}
    private record Name(Vec3 at, List<Shown> channels, boolean down) {}
    private record Drawn(List<Beam> beams, List<Name> names) {}

    private static View view = View.NOTHING;
    private static List<Line> lines = List.of();

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> {
            event.register(View.TYPE, (now, context) -> accept(now));
            event.register(Wave.TYPE, (wave, context) -> wave(wave));
        });
        NeoForge.EVENT_BUS.addListener(ResonatorView::extract);
        NeoForge.EVENT_BUS.addListener(ResonatorView::submit);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> accept(View.NOTHING));
    }

    /** For the picture scripts. */
    public static View view() {
        return view;
    }

    private static void accept(View now) {
        view = now;
        List<Line> found = new ArrayList<>();
        for (int channel = 0; channel < now.channels().size(); channel++) connect(channel, found);
        lines = found;
    }

    /** Every node of the channel is reached with as little line as possible: a line from each to each would be a tangle. */
    private static void connect(int channel, List<Line> found) {
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < view.nodes().size(); i++) if (view.nodes().get(i).channels().contains(channel)) left.add(i);
        if (left.size() < 2) return;
        int count = left.size();
        int[] nearest = new int[count];
        double[] away = new double[count];
        boolean[] done = new boolean[count];
        java.util.Arrays.fill(away, Double.MAX_VALUE);
        for (int step = 0, at = 0; step < count; step++) {
            done[at] = true;
            int next = -1;
            for (int i = 0; i < count; i++) {
                if (done[i]) continue;
                double distance = view.nodes().get(left.get(at)).pos().distSqr(view.nodes().get(left.get(i)).pos());
                if (distance < away[i]) {
                    away[i] = distance;
                    nearest[i] = at;
                }
                if (next < 0 || away[i] < away[next]) next = i;
            }
            if (next < 0) return;
            // The lower number first, so that all lines between the same two nodes agree on which side is which.
            int a = Math.min(left.get(next), left.get(nearest[next])), b = Math.max(left.get(next), left.get(nearest[next]));
            found.add(new Line(a, b, beside(a, channel), beside(b, channel), NodeScreen.light(view.channels().get(channel).colour())));
            at = next;
        }
    }

    private static float beside(int spot, int channel) {
        List<Integer> channels = view.nodes().get(spot).channels();
        return channels.indexOf(channel) - (channels.size() - 1) / 2F;
    }

    private static Vec3 surface(Level level, BlockPos pos, Direction face, double above) {
        return NodeSurface.of(level, pos, face).in(pos, face).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(above));
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (view.nodes().isEmpty() || minecraft.player == null || !NodeSigns.holds(minecraft.player)) return;
        ClientLevel level = event.getLevel();
        List<Vec3> at = view.nodes().stream().map(spot -> surface(level, spot.pos(), spot.face(), ABOVE)).toList();
        List<Beam> beams = new ArrayList<>(lines.size());
        for (Line line : lines) {
            Vec3 a = at.get(line.from), b = at.get(line.to), along = b.subtract(a), side = along.cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1.0E-4 * along.lengthSqr() ? new Vec3(1, 0, 0) : side.normalize();
            beams.add(new Beam(a.add(side.scale(line.besideFrom * BESIDE)), b.add(side.scale(line.besideTo * BESIDE)), line.colour));
        }
        Vec3 eye = minecraft.gameRenderer.mainCamera().position();
        List<Name> names = new ArrayList<>();
        for (int i = 0; i < at.size(); i++) {
            Spot spot = view.nodes().get(i);
            if (at.get(i).closerThan(eye, NAME_RANGE)) names.add(new Name(at.get(i), spot.channels().stream().map(view.channels()::get).toList(), spot.face() == Direction.DOWN));
        }
        names.sort(Comparator.comparingDouble(name -> name.at.distanceToSqr(eye)));
        event.getRenderState().setRenderData(KEY, new Drawn(beams, List.copyOf(names.subList(0, Math.min(NAMES, names.size())))));
    }

    private static void submit(SubmitCustomGeometryEvent event) {
        Drawn drawn = event.getLevelRenderState().getRenderData(KEY);
        if (drawn == null) return;
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack stack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        collector.submitCustomGeometry(stack, Glow.LINE_THROUGH, (pose, out) -> drawn.beams.forEach(beam -> beam(pose, out, beam, eye, 0.3F))); // what is behind a wall, faint
        collector.submitCustomGeometry(stack, Glow.LINE, (pose, out) -> drawn.beams.forEach(beam -> beam(pose, out, beam, eye, 1F)));
        Font font = Minecraft.getInstance().font;
        Quaternionf turn = event.getLevelRenderState().cameraRenderState.orientation;
        for (Name name : drawn.names) {
            stack.pushPose();
            stack.translate(name.at.subtract(eye));
            stack.rotate(turn);
            float scale = 0.0125F * Math.clamp((float) name.at.distanceTo(eye) / 5F, 1F, 3F);
            stack.scale(scale, -scale, scale);
            int rows = name.channels.size();
            for (int i = 0; i < rows; i++) {
                Component text = Component.literal(name.channels.get(i).name());
                float y = name.down ? 12 + i * 11 : -16 - (rows - 1 - i) * 11;
                collector.submitText(stack, -font.width(text) / 2F, y, text.getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT,
                        NodeScreen.light(name.channels.get(i).colour()), 0xA0081217, 0);
            }
            stack.popPose();
        }
    }

    /** Cut into pieces, so that it is a thin line both near and far away. */
    private static void beam(PoseStack.Pose pose, VertexConsumer out, Beam beam, Vec3 eye, float strength) {
        Vec3 a = beam.from.subtract(eye), along = beam.to.subtract(beam.from), side = along.cross(a);
        if (side.lengthSqr() < 1.0E-8) return; // looking along it
        side = side.normalize();
        int pieces = Math.clamp((int) (along.length() / 4) + 1, 1, 64);
        int halo = ARGB.color(0.3F * strength, beam.colour), core = ARGB.color(0.9F * strength, ARGB.srgbLerp(0.12F, beam.colour, -1));
        for (int i = 0; i < pieces; i++) {
            Vec3 p = a.add(along.scale(i / (double) pieces)), q = a.add(along.scale((i + 1) / (double) pieces));
            strip(pose, out, p, q, side, 2.6, halo);
            strip(pose, out, p, q, side, 1, core);
        }
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer out, Vec3 p, Vec3 q, Vec3 side, double width, int colour) {
        Vec3 atP = side.scale(width * thin(p)), atQ = side.scale(width * thin(q));
        for (Vec3 corner : new Vec3[] {p.subtract(atP), p.add(atP), q.add(atQ), q.subtract(atQ)}) out.addVertex(pose, (float) corner.x, (float) corner.y, (float) corner.z).setColor(colour);
    }

    private static double thin(Vec3 at) {
        return Math.max(0.006, at.length() * 0.0009);
    }

    // ---- waves

    private static void wave(Wave wave) {
        Minecraft minecraft = Minecraft.getInstance();
        ParticleStatus wanted = minecraft.options.particles().get();
        if (minecraft.level == null || !ModConfig.CLIENT.nodeWaves.get() || wanted == ParticleStatus.MINIMAL || wanted == ParticleStatus.DECREASED && minecraft.level.getRandom().nextBoolean()) return;
        Vec3 from = surface(minecraft.level, wave.from(), wave.fromFace(), 0.3), to = surface(minecraft.level, wave.to(), wave.toFace(), 0.3);
        if (!from.closerThan(to, ModConfig.CLIENT.nodeWaveRange.get())) return;
        // The wave of the sculk sensor, smaller.
        Particle particle = minecraft.particleEngine.createParticle(new VibrationParticleOption(new Point(to), Math.max(14, (int) (from.distanceTo(to) * 2.5))), from.x, from.y, from.z, 0, 0, 0);
        if (particle != null) particle.scale(0.8F);
    }

    /** Never saved or sent, so it needs no type. */
    private record Point(Vec3 at) implements PositionSource {
        @Override
        public Optional<Vec3> getPosition(Level level) {
            return Optional.of(at);
        }

        @Override
        public PositionSourceType<? extends PositionSource> getType() {
            throw new UnsupportedOperationException();
        }
    }

    private ResonatorView() {}
}
