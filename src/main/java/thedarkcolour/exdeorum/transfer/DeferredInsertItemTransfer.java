package thedarkcolour.exdeorum.transfer;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Item handler wrapper for blocks whose insertion has side effects outside the item slot (barrels
 * mix/compost the item into their tank, crucibles melt it). Inserting through
 * {@link LegacyItemHandlerTransfer} applied those side effects immediately, so a transaction that was
 * simulated or aborted (pipes often do this) still turned water into slime while the milk bucket stayed
 * in the pipe.
 * <p>
 * Here an insertion is only validated inside the transaction and actually performed when the outermost
 * transaction commits. Any remainder item (e.g. the empty bucket left from a milk bucket) is handed to
 * {@code remainderSink} instead of being reported as "not inserted". Extraction keeps the snapshot
 * behaviour of {@link LegacyItemHandlerTransfer}.
 */
public class DeferredInsertItemTransfer extends SnapshotJournal<List<DeferredInsertItemTransfer.PendingInsert>> implements ResourceHandler<ItemResource> {
    private final ItemStackHandler handler;
    private final LegacyItemHandlerTransfer slots;
    private final Consumer<ItemStack> remainderSink;
    private List<PendingInsert> pending = List.of();

    public DeferredInsertItemTransfer(ItemStackHandler handler, Consumer<ItemStack> remainderSink) {
        this.handler = handler;
        this.slots = new LegacyItemHandlerTransfer(handler);
        this.remainderSink = remainderSink;
    }

    @Override
    public int size() {
        return this.slots.size();
    }

    @Override
    public ItemResource getResource(int index) {
        return this.slots.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return this.slots.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return this.slots.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return this.slots.isValid(index, resource);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0 || index < 0 || index >= this.handler.getSlots()) {
            return 0;
        }
        // These blocks process one item at a time; the block state only changes on commit
        for (var insert : this.pending) {
            if (insert.index == index) {
                return 0;
            }
        }

        var stack = resource.toStack(1);
        var remainder = this.handler.insertItem(index, stack.copy(), true);
        if (!remainder.isEmpty() && ItemStack.isSameItemSameComponents(remainder, stack)) {
            return 0;
        }

        updateSnapshots(transaction);
        var newPending = new ArrayList<>(this.pending);
        newPending.add(new PendingInsert(index, stack));
        this.pending = List.copyOf(newPending);
        return 1;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return this.slots.extract(index, resource, amount, transaction);
    }

    @Override
    protected List<PendingInsert> createSnapshot() {
        return this.pending;
    }

    @Override
    protected void revertToSnapshot(List<PendingInsert> snapshot) {
        this.pending = snapshot;
    }

    @Override
    protected void onRootCommit(List<PendingInsert> originalState) {
        var inserts = this.pending;
        this.pending = List.of();
        for (var insert : inserts) {
            var remainder = this.handler.insertItem(insert.index, insert.stack, false);
            // Either the crafting remainder, or the item itself if the block changed in the meantime
            if (!remainder.isEmpty()) {
                this.remainderSink.accept(remainder);
            }
        }
    }

    record PendingInsert(int index, ItemStack stack) {
    }
}
