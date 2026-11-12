package dev.claudelib.api.menu;

import dev.claudelib.api.action.ClickAction;
import dev.claudelib.api.item.ItemTemplate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Optional opening animation of a menu ({@code animation:} in YAML): which slots appear on which tick
 * after the menu opens. Slots not listed in any frame are shown immediately; listed slots stay empty
 * (or show {@link #placeholder()}) and are not clickable until their frame.
 *
 * <pre>{@code
 * Menu.builder(this, "main")
 *         .title("Main")
 *         .rows(3)
 *         .animation(MenuAnimation.builder()
 *                 .frame(0, "13")
 *                 .frame(2, "12,14")
 *                 .frame(4, "10-16")
 *                 .sound("minecraft:block.note_block.hat 1 2")
 *                 .build());
 * }</pre>
 *
 * @param frames         frames sorted by tick; each slot appears in at most one frame
 * @param sound          {@code sound}: played on every frame that reveals slots
 * @param finishSound    {@code finish_sound}: played when the last frame is shown
 * @param placeholder    {@code placeholder}: item shown in a slot until it appears (empty = nothing)
 * @param skipOnClick    {@code skip_on_click}: a click in the menu shows everything at once (click is consumed)
 * @param finishActions  {@code finish_commands}: run when the animation ends (also after a skip)
 */
public record MenuAnimation(
        List<Frame> frames,
        Optional<String> sound,
        Optional<String> finishSound,
        Optional<ItemTemplate> placeholder,
        boolean skipOnClick,
        List<ClickAction> finishActions) {

    /**
     * One animation step.
     *
     * <pre>{@code new MenuAnimation.Frame(4, List.of(10, 11, 12)); }</pre>
     *
     * @param tick  ticks after opening, {@code >= 0}
     * @param slots slots that appear on this tick
     */
    public record Frame(int tick, List<Integer> slots) {
        public Frame {
            if (tick < 0) {
                throw new IllegalArgumentException("Animation tick must be >= 0, got " + tick);
            }
            slots = List.copyOf(slots);
        }
    }

    public MenuAnimation {
        Objects.requireNonNull(sound, "sound");
        Objects.requireNonNull(finishSound, "finishSound");
        Objects.requireNonNull(placeholder, "placeholder");
        List<Frame> sorted = new ArrayList<>(frames);
        sorted.sort(Comparator.comparingInt(Frame::tick));
        frames = List.copyOf(sorted);
        finishActions = List.copyOf(finishActions);
    }

    /**
     * New builder.
     *
     * <pre>{@code MenuAnimation.builder().frame(0, "4").frame(3, "3,5").build(); }</pre>
     *
     * @return builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Tick of the last frame.
     *
     * <pre>{@code int length = animation.duration(); }</pre>
     *
     * @return last tick, 0 without frames
     */
    public int duration() {
        return frames.isEmpty() ? 0 : frames.getLast().tick();
    }

    /**
     * All slots that are revealed by some frame.
     *
     * <pre>{@code boolean animated = animation.animatedSlots().contains(13); }</pre>
     *
     * @return slots in frame order
     */
    public Set<Integer> animatedSlots() {
        Set<Integer> out = new LinkedHashSet<>();
        frames.forEach(f -> out.addAll(f.slots()));
        return out;
    }

    /**
     * Builder for {@link MenuAnimation}. Builder methods mirror the YAML keys.
     *
     * <pre>{@code
     * MenuAnimation anim = MenuAnimation.builder()
     *         .frame(0, 4)
     *         .frame(2, 3, 5)
     *         .placeholder(ItemTemplate.of(Material.BLACK_STAINED_GLASS_PANE).name(" "))
     *         .finishCommands("[sound] minecraft:entity.player.levelup")
     *         .build();
     * }</pre>
     */
    public static final class Builder {
        private final Map<Integer, Set<Integer>> frames = new TreeMap<>();
        private String sound;
        private String finishSound;
        private ItemTemplate placeholder;
        private boolean skipOnClick = true;
        private final List<ClickAction> finishActions = new ArrayList<>();

        private Builder() {
        }

        /**
         * Adds slots to the frame at {@code tick} (frames with the same tick are merged).
         *
         * @param tick  ticks after opening, {@code >= 0}
         * @param slots slots
         * @return this
         */
        public Builder frame(int tick, int... slots) {
            if (tick < 0) {
                throw new IllegalArgumentException("Animation tick must be >= 0, got " + tick);
            }
            Set<Integer> set = frames.computeIfAbsent(tick, t -> new LinkedHashSet<>());
            Arrays.stream(slots).forEach(set::add);
            return this;
        }

        /**
         * Adds slots to the frame at {@code tick}.
         *
         * @param tick  ticks after opening
         * @param slots slot spec such as {@code "10-16,19"}
         * @return this
         */
        public Builder frame(int tick, String slots) {
            return frame(tick, Slots.parse(slots).stream().mapToInt(Integer::intValue).toArray());
        }

        /** @param sound {@code sound}, e.g. {@code "minecraft:block.note_block.hat 1 2"} @return this */
        public Builder sound(String sound) {
            this.sound = sound;
            return this;
        }

        /** @param sound {@code finish_sound} @return this */
        public Builder finishSound(String sound) {
            this.finishSound = sound;
            return this;
        }

        /** @param placeholder {@code placeholder} item for not-yet-shown slots @return this */
        public Builder placeholder(ItemTemplate placeholder) {
            this.placeholder = placeholder;
            return this;
        }

        /** @param skip {@code skip_on_click} (default {@code true}) @return this */
        public Builder skipOnClick(boolean skip) {
            this.skipOnClick = skip;
            return this;
        }

        /** @param lines {@code finish_commands} @return this */
        public Builder finishCommands(String... lines) {
            finishActions.addAll(ClickAction.lines(lines));
            return this;
        }

        /** @param action run when the animation ends @return this */
        public Builder onFinish(ClickAction action) {
            finishActions.add(Objects.requireNonNull(action, "action"));
            return this;
        }

        /**
         * Builds the animation. A slot listed in several frames appears on its earliest tick.
         *
         * @return immutable animation
         */
        public MenuAnimation build() {
            Set<Integer> seen = new LinkedHashSet<>();
            List<Frame> out = new ArrayList<>();
            for (Map.Entry<Integer, Set<Integer>> e : frames.entrySet()) {
                List<Integer> slots = e.getValue().stream().filter(seen::add).toList();
                if (!slots.isEmpty()) {
                    out.add(new Frame(e.getKey(), slots));
                }
            }
            return new MenuAnimation(out, Optional.ofNullable(sound), Optional.ofNullable(finishSound),
                    Optional.ofNullable(placeholder), skipOnClick, finishActions);
        }
    }
}
