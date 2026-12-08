package ml.mypals.carpetgui.ui.container;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import ml.mypals.carpetgui.ui.base.BaseParentUIComponent;
import ml.mypals.carpetgui.ui.core.HorizontalAlignment;
import ml.mypals.carpetgui.ui.core.Insets;
import ml.mypals.carpetgui.ui.core.OwoUIGraphics;
import ml.mypals.carpetgui.ui.core.ParentUIComponent;
import ml.mypals.carpetgui.ui.core.PositionedRectangle;
import ml.mypals.carpetgui.ui.core.Size;
import ml.mypals.carpetgui.ui.core.Sizing;
import ml.mypals.carpetgui.ui.core.UIComponent;
import ml.mypals.carpetgui.ui.core.VerticalAlignment;
import ml.mypals.carpetgui.ui.util.Observable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.apache.commons.lang3.mutable.MutableInt;
import org.jetbrains.annotations.Nullable;

public class FlowLayout extends BaseParentUIComponent {
   protected final List<UIComponent> children = new ArrayList();
   protected final List<UIComponent> childrenView;
   protected final Algorithm algorithm;
   protected Size contentSize;
   protected Observable<Integer> gap;
   protected @Nullable PositionedRectangle cullingViewport;
   protected List<UIComponent> unculledChildren = List.of();

   protected FlowLayout(Sizing horizontalSizing, Sizing verticalSizing, Algorithm algorithm) {
      super(horizontalSizing, verticalSizing);
      this.childrenView = Collections.unmodifiableList(this.children);
      this.contentSize = Size.zero();
      this.gap = Observable.<Integer>of(0);
      this.algorithm = algorithm;
      this.gap.observe((integer) -> this.updateLayout());
   }

   protected int determineHorizontalContentSize(Sizing sizing) {
      return this.contentSize.width() + ((Insets)this.padding.get()).horizontal();
   }

   protected int determineVerticalContentSize(Sizing sizing) {
      return this.contentSize.height() + ((Insets)this.padding.get()).vertical();
   }

   public void layout(Size space) {
      this.algorithm.layout(this);
      if (this.cullingViewport != null) {
         this.unculledChildren = List.of();
      }
   }

   public FlowLayout child(UIComponent child) {
      this.children.add(child);
      this.updateLayout();
      return this;
   }

   public FlowLayout children(Collection<? extends UIComponent> children) {
      this.children.addAll(children);
      this.updateLayout();
      return this;
   }

   public FlowLayout child(int index, UIComponent child) {
      this.children.add(index, child);
      this.updateLayout();
      return this;
   }

   public FlowLayout children(int index, Collection<? extends UIComponent> children) {
      this.children.addAll(index, children);
      this.updateLayout();
      return this;
   }

   public FlowLayout removeChild(UIComponent child) {
      if (this.children.remove(child)) {
         child.carpetGUI$dismount(UIComponent.DismountReason.REMOVED);
         this.updateLayout();
      }

      return this;
   }

   public FlowLayout clearChildren() {
      for(UIComponent child : this.children) {
         child.carpetGUI$dismount(UIComponent.DismountReason.REMOVED);
      }

      this.children.clear();
      this.updateLayout();
      return this;
   }

   public List<UIComponent> children() {
      return this.childrenView;
   }

   public FlowLayout gap(int gap) {
      this.gap.set(gap);
      return this;
   }

   public int gap() {
      return (Integer)this.gap.get();
   }

   public FlowLayout cullOutside(@Nullable PositionedRectangle viewport) {
      this.cullingViewport = viewport;
      this.unculledChildren = List.of();
      return this;
   }

   private static boolean overlaps(UIComponent child, int minY, int maxY, PositionedRectangle viewport) {
      return child.carpetGUI$y() < maxY && child.carpetGUI$y() + child.carpetGUI$height() > minY
         && child.carpetGUI$x() < viewport.carpetGUI$x() + viewport.carpetGUI$width() && child.carpetGUI$x() + child.carpetGUI$width() > viewport.carpetGUI$x();
   }

   protected void updateChildren(float delta, int mouseX, int mouseY) {
      PositionedRectangle viewport = this.cullingViewport;
      if (viewport == null) {
         super.updateChildren(delta, mouseX, mouseY);
         return;
      }

      int height = viewport.carpetGUI$height();
      int minY = viewport.carpetGUI$y() - height;
      int maxY = viewport.carpetGUI$y() + height * 2;
      List<UIComponent> previous = this.unculledChildren;
      List<UIComponent> current = new ArrayList<>();
      for(int i = 0; i < this.children.size(); ++i) {
         UIComponent child = this.children.get(i);
         if (overlaps(child, minY, maxY, viewport)) {
            child.carpetGUI$update(delta, mouseX, mouseY);
            current.add(child);
         }
      }

      for(UIComponent child : previous) {
         if (!current.contains(child)) {
            child.carpetGUI$update(delta, Integer.MIN_VALUE, Integer.MIN_VALUE);
         }
      }

      this.unculledChildren = current;
   }

   public @Nullable UIComponent childAt(int x, int y) {
      if (this.cullingViewport == null) {
         return super.childAt(x, y);
      }

      for(int i = this.unculledChildren.size() - 1; i >= 0; --i) {
         UIComponent child = this.unculledChildren.get(i);
         if (child.carpetGUI$isInBoundingBox((double)x, (double)y)) {
            return child instanceof ParentUIComponent parent ? parent.childAt(x, y) : child;
         }
      }

      return this.carpetGUI$isInBoundingBox((double)x, (double)y) ? this : null;
   }

   public void forEachDescendantWhere(Consumer<UIComponent> action, Predicate<UIComponent> condition) {
      if (this.cullingViewport == null) {
         super.forEachDescendantWhere(action, condition);
         return;
      }

      action.accept(this);
      for(UIComponent child : this.unculledChildren) {
         if (condition.test(child)) {
            if (child instanceof ParentUIComponent parent) {
               parent.forEachDescendantWhere(action, condition);
            } else {
               action.accept(child);
            }
         }
      }
   }

   public void carpetGUI$draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
      super.carpetGUI$draw(graphics, mouseX, mouseY, partialTicks, delta);
      PositionedRectangle viewport = this.cullingViewport;
      if (viewport == null) {
         this.drawChildren(graphics, mouseX, mouseY, partialTicks, delta, this.children);
         return;
      }

      int minY = viewport.carpetGUI$y();
      int maxY = minY + viewport.carpetGUI$height();
      List<UIComponent> visible = new ArrayList<>();
      for(int i = 0; i < this.children.size(); ++i) {
         UIComponent child = this.children.get(i);
         if (overlaps(child, minY, maxY, viewport)) {
            visible.add(child);
         }
      }

      this.drawChildren(graphics, mouseX, mouseY, partialTicks, delta, visible);
   }

   public MutableComponent carpetGUI$inspectorDescriptor() {
      MutableComponent descriptor = super.carpetGUI$inspectorDescriptor();
      return this.gap() == 0 ? descriptor : descriptor.append(Component.literal(" [" + this.gap() + "]"));
   }

   public MutableComponent inspectorDescriptor() {
      return this.carpetGUI$inspectorDescriptor();
   }

   @FunctionalInterface
   public interface Algorithm {
      Algorithm HORIZONTAL = (container) -> {
         MutableInt layoutWidth = new MutableInt(0);
         MutableInt layoutHeight = new MutableInt(0);
         ArrayList<UIComponent> layout = new ArrayList();
         Insets padding = (Insets)container.padding.get();
         Size childSpace = container.calculateChildSpace(container.space);
         container.children.forEach((child) -> child.carpetGUI$inflate(childSpace));
         Objects.requireNonNull(container);
         MountingHelper mountState = MountingHelper.mountEarly((x$0, x$1) -> container.mountChild(x$0, x$1), container.children, (child) -> {
            layout.add(child);
            child.carpetGUI$mount(container, container.x + padding.left() + ((Insets)child.carpetGUI$margins().get()).left() + layoutWidth.intValue(), container.y + padding.top() + ((Insets)child.carpetGUI$margins().get()).top());
            Size childSize = child.carpetGUI$fullSize();
            layoutWidth.add(childSize.width() + container.gap());
            if (childSize.height() > layoutHeight.intValue()) {
               layoutHeight.setValue(childSize.height());
            }
         });
         layoutWidth.subtract(container.gap());
         container.contentSize = Size.of(layoutWidth.intValue(), layoutHeight.intValue());
         container.applySizing();
         if (container.verticalAlignment() != VerticalAlignment.TOP) {
            for(UIComponent component : layout) {
               component.carpetGUI$updateY(component.carpetGUI$baseY() + container.verticalAlignment().align(component.carpetGUI$fullSize().height(), container.height - padding.vertical()));
            }
         }

         if (container.horizontalAlignment() != HorizontalAlignment.LEFT) {
            for(UIComponent component : layout) {
               if (container.horizontalAlignment() == HorizontalAlignment.CENTER) {
                  component.carpetGUI$updateX(component.carpetGUI$baseX() + (container.width - padding.horizontal() - layoutWidth.intValue()) / 2);
               } else {
                  component.carpetGUI$updateX(component.carpetGUI$baseX() + (container.width - padding.horizontal() - layoutWidth.intValue()));
               }
            }
         }

         mountState.mountLate();
      };

      Algorithm VERTICAL = (container) -> {
         MutableInt layoutHeight = new MutableInt(0);
         MutableInt layoutWidth = new MutableInt(0);
         ArrayList<UIComponent> layout = new ArrayList();
         Insets padding = (Insets)container.padding.get();
         Size childSpace = container.calculateChildSpace(container.space);
         container.children.forEach((child) -> child.carpetGUI$inflate(childSpace));
         Objects.requireNonNull(container);
         MountingHelper mountState = MountingHelper.mountEarly((x$0, x$1) -> container.mountChild(x$0, x$1), container.children, (child) -> {
            layout.add(child);
            child.carpetGUI$mount(container, container.x + padding.left() + ((Insets)child.carpetGUI$margins().get()).left(), container.y + padding.top() + ((Insets)child.carpetGUI$margins().get()).top() + layoutHeight.intValue());
            Size childSize = child.carpetGUI$fullSize();
            layoutHeight.add(childSize.height() + container.gap());
            if (childSize.width() > layoutWidth.intValue()) {
               layoutWidth.setValue(childSize.width());
            }
         });
         layoutHeight.subtract(container.gap());
         container.contentSize = Size.of(layoutWidth.intValue(), layoutHeight.intValue());
         container.applySizing();
         if (container.horizontalAlignment() != HorizontalAlignment.LEFT) {
            for(UIComponent component : layout) {
               component.carpetGUI$updateX(component.carpetGUI$baseX() + container.horizontalAlignment().align(component.carpetGUI$fullSize().width(), container.width - padding.horizontal()));
            }
         }

         if (container.verticalAlignment() != VerticalAlignment.TOP) {
            for(UIComponent component : layout) {
               if (container.verticalAlignment() == VerticalAlignment.CENTER) {
                  component.carpetGUI$updateY(component.carpetGUI$baseY() + (container.height - padding.vertical() - layoutHeight.intValue()) / 2);
               } else {
                  component.carpetGUI$updateY(component.carpetGUI$baseY() + (container.height - padding.vertical() - layoutHeight.intValue()));
               }
            }
         }

         mountState.mountLate();
      };

      void layout(FlowLayout var1);
   }

   public static class MountingHelper {
      protected final ComponentSink sink;
      protected final List<UIComponent> lateChildren;

      protected MountingHelper(ComponentSink sink, List<UIComponent> children) {
         this.sink = sink;
         this.lateChildren = children;
      }

      public static MountingHelper mountEarly(ComponentSink sink, List<UIComponent> children, java.util.function.Consumer<UIComponent> layoutFunc) {
         ArrayList<UIComponent> lateChildren = new ArrayList<>();
         for(UIComponent child : children) {
            if (!((ml.mypals.carpetgui.ui.core.Positioning)child.carpetGUI$positioning().get()).isRelative()) {
               sink.accept(child, layoutFunc);
            } else {
               lateChildren.add(child);
            }
         }
         return new MountingHelper(sink, lateChildren);
      }

      public void mountLate() {
         for(UIComponent child : this.lateChildren) {
            this.sink.accept(child, (component) -> {
               throw new IllegalStateException("A layout-positioned child was mounted late");
            });
         }
         this.lateChildren.clear();
      }

      @FunctionalInterface
      public interface ComponentSink {
         void accept(UIComponent child, java.util.function.Consumer<UIComponent> layoutFunc);
      }
   }
}
