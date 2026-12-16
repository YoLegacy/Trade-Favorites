package com.example.tradefavorites.trade;

import com.example.tradefavorites.config.ConfigManager;
import com.example.tradefavorites.config.ModConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * "Trade all favorites". Every action is a vanilla packet:
 * <ul>
 *   <li>trade selection = the screen's own syncRecipeIndex() -> SelectMerchantTradeC2SPacket
 *       (vanilla auto-fills the ingredient slots on both sides);</li>
 *   <li>taking the result = ClientPlayerInteractionManager#clickSlot with QUICK_MOVE (shift-click),
 *       which repeats the trade until the stock or the ingredients run out.</li>
 * </ul>
 * The client simulates every click with the same code the server runs, so the result slot and the
 * inventory are correct the instant a packet is sent. That makes it safe to run several steps inside
 * ONE tick: the server processes the packets in order against the same state.
 *
 * Speed is a packet budget per tick ({@link ModConfig#packetsPerTick}, 0 = unlimited = the whole batch
 * in a single tick), optionally followed by a pause ({@link ModConfig#burstDelayTicks}) for servers with
 * a packet rate limit. Runs silently: no chat / action-bar messages.
 */
public final class TradeExecutor {

    private static final TradeExecutor INSTANCE = new TradeExecutor();

    private static final int INPUT_SLOT_A = 0;
    private static final int INPUT_SLOT_B = 1;
    private static final int OUTPUT_SLOT = 2;
    private static final int MAX_TRADES_PER_JOB = 4096;
    private static final int MAX_CLEANUP_ATTEMPTS = 4;
    /** Hard cap on steps in one tick, so a pathological batch can never freeze the client. */
    private static final int MAX_STEPS_PER_TICK = 2048;

    public static TradeExecutor get() {
        return INSTANCE;
    }

    private static final class Job {
        final int displayIndex;
        boolean selected;
        boolean justSelected;
        int stalls;
        int trades;

        Job(int displayIndex) {
            this.displayIndex = displayIndex;
        }
    }

    private final Deque<Job> queue = new ArrayDeque<>();
    private int cooldown;
    private boolean cleanup;
    private int cleanupAttempts;

    private TradeExecutor() {
    }

    public boolean isBusy() {
        return !queue.isEmpty() || cleanup;
    }

    /** Queues one job per display index. Ignored while a previous batch is still running. */
    public void enqueue(List<Integer> displayIndices) {
        if (isBusy() || displayIndices.isEmpty()) {
            return;
        }
        for (int index : displayIndices) {
            queue.add(new Job(index));
        }
        cooldown = 0;
        cleanup = true;
        cleanupAttempts = 0;
    }

    public void cancel() {
        queue.clear();
        cleanup = false;
    }

    /** Called once per client tick; also the place the batch is first run, so "instant" means the same tick. */
    public void tick(MinecraftClient client) {
        if (!isBusy()) {
            return;
        }
        ClientPlayerEntity player = client.player;
        Screen current = client.currentScreen;
        if (player == null || client.interactionManager == null || !(current instanceof MerchantScreen merchantScreen)) {
            cancel();
            return;
        }
        if (!(current instanceof TradeScreenAccess access)) {
            cancel();
            return;
        }
        MerchantScreenHandler handler = merchantScreen.getScreenHandler();
        if (player.currentScreenHandler != handler) {
            cancel();
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }

        ModConfig cfg = ConfigManager.get();
        int budget = cfg.packetsPerTick <= 0 ? Integer.MAX_VALUE : cfg.packetsPerTick;
        int sent = 0;
        int steps = 0;
        while (isBusy() && sent < budget && steps++ < MAX_STEPS_PER_TICK) {
            sent += step(client, player, handler, access);
        }
        if (isBusy() && cfg.burstDelayTicks > 0) {
            cooldown = cfg.burstDelayTicks; // rest after a burst that used up the budget
        }
    }

    /** One state-machine step. @return how many packets it sent (0 for steps that only advance the queue). */
    private int step(MinecraftClient client, ClientPlayerEntity player, MerchantScreenHandler handler,
                     TradeScreenAccess access) {
        Job job = queue.peek();
        if (job == null) {
            return finishStep(client, player, handler);
        }

        TradeOfferList offers = handler.getRecipes();
        if (job.displayIndex < 0 || job.displayIndex >= offers.size()) {
            queue.poll();
            return 0;
        }
        TradeOffer offer = offers.get(job.displayIndex);
        if (offer.isDisabled()) { // out of stock / locked: skip
            queue.poll();
            return 0;
        }
        if (!handler.getCursorStack().isEmpty()) {
            queue.clear(); // can't trade with an item on the cursor; ingredients are still handed back
            return 0;
        }

        if (!job.selected) {
            // Always (re)select first so a stale result from the previous job can never be taken.
            access.tf$selectTrade(job.displayIndex);
            job.selected = true;
            job.justSelected = true;
            return 1;
        }

        ItemStack output = handler.getSlot(OUTPUT_SLOT).getStack();
        boolean outputMatches = !output.isEmpty()
                && ItemStack.areItemsAndComponentsEqual(output, offer.getSellItem())
                && output.getCount() == offer.getSellItem().getCount();

        if (!outputMatches) {
            if (job.justSelected) {
                queue.poll(); // selected + auto-filled and still no result: out of ingredients
                return 0;
            }
            // Ingredients ran out mid-job: re-select once to auto-fill from the inventory again.
            access.tf$selectTrade(job.displayIndex);
            job.justSelected = true;
            return 1;
        }
        job.justSelected = false;

        int usesBefore = offer.getUses();
        client.interactionManager.clickSlot(handler.syncId, OUTPUT_SLOT, 0, SlotActionType.QUICK_MOVE, player);
        int done = Math.max(0, offer.getUses() - usesBefore);
        job.trades += done;
        job.stalls = done == 0 ? job.stalls + 1 : 0;

        if (job.stalls >= 3 || job.trades >= MAX_TRADES_PER_JOB) {
            queue.remove(job);
        }
        return 1;
    }

    /** Hands any leftover ingredients back to the inventory, one slot per step. */
    private int finishStep(MinecraftClient client, ClientPlayerEntity player, MerchantScreenHandler handler) {
        if (cleanupAttempts < MAX_CLEANUP_ATTEMPTS) {
            for (int slot : new int[] {INPUT_SLOT_A, INPUT_SLOT_B}) {
                if (!handler.getSlot(slot).getStack().isEmpty()) {
                    cleanupAttempts++;
                    client.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, player);
                    return 1;
                }
            }
        }
        cleanup = false;
        return 0;
    }
}
