package dev.totem.remnant.client.screen;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.input.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.network.chat.Component;
/** Read-only lifecycle wrappers; all visuals and slot rendering remain Mojang's production paths. */
final class SidebarNativeScreens {
    private SidebarNativeScreens() { }
    static final class InventoryView extends InventoryScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override protected void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        dev.totem.core.api.v1.client.observer.ObserverRemoteCursor cursor;
        @Override public void extractCarriedItem(GuiGraphicsExtractor graphics) {
            if (cursor != null && !menu.getCarried().isEmpty()) {
                int x = (int) cursor.screenX(0, width) - 8;
                int y = (int) cursor.screenY(0, height) - 8;
                graphics.item(menu.getCarried(), x, y);
                graphics.itemDecorations(font, menu.getCarried(), x, y);
            }
        }
        @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
            remnant$applyRecipeState();
            super.extractRenderState(graphics);
            if (cursor != null) {
                int x = (int) cursor.screenX(0, width);
                int y = (int) cursor.screenY(0, height);
                graphics.fill(x - 3, y, x + 4, y + 1, 0xFFFFFFFF);
                graphics.fill(x, y - 3, x + 1, y + 4, 0xFFFFFFFF);
            }
        }
        InventoryView(RemotePlayer target, Runnable stop) { super(target); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class CraftingView extends CraftingScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override protected void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        CraftingView(CraftingMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class EnchantingView extends EnchantmentScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override protected void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        EnchantingView(EnchantmentMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class ChestView extends ContainerScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override protected void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        ChestView(ChestMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class FurnaceView extends FurnaceScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        FurnaceView(FurnaceMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class SmokerView extends SmokerScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        SmokerView(SmokerMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class BlastFurnaceView extends BlastFurnaceScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        BlastFurnaceView(BlastFurnaceMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class AnvilView extends AnvilScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        AnvilView(AnvilMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class StonecutterView extends StonecutterScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            var state = (dev.totem.remnant.mixin.client.SidebarStonecutterScreenAccessor) (Object) this;
            var previousArea = state.remnant$getRecipeArea();
            if (previousArea != null) previousArea.visitWidgets(this::removeWidget);
            super.init();
            state.remnant$initButtons();
            remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        StonecutterView(StonecutterMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class SmithingView extends SmithingScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        SmithingView(SmithingMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class GrindstoneView extends GrindstoneScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        GrindstoneView(GrindstoneMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class LoomView extends LoomScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            var state = (dev.totem.remnant.mixin.client.SidebarLoomScreenAccessor) (Object) this;
            var previousArea = state.remnant$getRecipeArea();
            if (previousArea != null) previousArea.visitWidgets(this::removeWidget);
            super.init();
            state.remnant$setBannerStack(net.minecraft.world.item.ItemStack.EMPTY);
            state.remnant$setDyeStack(net.minecraft.world.item.ItemStack.EMPTY);
            state.remnant$setPatternStack(net.minecraft.world.item.ItemStack.EMPTY);
            state.remnant$containerChanged();
            remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        LoomView(LoomMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class CartographyView extends CartographyTableScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        CartographyView(CartographyTableMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class BrewingView extends BrewingStandScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        BrewingView(BrewingStandMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class HopperView extends HopperScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        HopperView(HopperMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
    static final class MerchantView extends MerchantScreen implements SidebarProjection {
        private final RemotePlayer target;
        private final Runnable stop;
        private boolean stopped;
        private int[] data = new int[10];
        private java.util.Map<String,String> metadata = java.util.Map.of();
        @Override public void remnant$recipeState(int[] data, java.util.Map<String,String> metadata) {
            this.data=data.clone();this.metadata=java.util.Map.copyOf(metadata);
        }
        @Override public void init() {
            super.init(); repositionElements(); remnant$applyRecipeState();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        }
        private void remnant$applyRecipeState() {
            RemnantSidebarObserverScreenProvider.recipeState(this,data,metadata);
            if ((Object)this instanceof AbstractRecipeBookScreen<?> recipe) {
                var access=(dev.totem.remnant.mixin.client.SidebarAbstractRecipeBookScreenAccessor)recipe;
                updateScreenPositions();
            }
        }
        @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
            remnant$applyRecipeState();super.extractRenderState(g);
        }
        MerchantView(MerchantMenu menu, Inventory inventory, Component title, RemotePlayer target, Runnable stop) { super(menu, inventory, title); this.target = target; this.stop = stop; }

        @Override public RemotePlayer remnant$target() { return target; }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
}
