package net.yiran.sbtetra.core.mixins.slashblade;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.recipe.RequestDefinition;
import mods.flammpfeil.slashblade.recipe.SlashBladeIngredient;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistries;
import net.yiran.sbtetra.Config;
import net.yiran.sbtetra.SlashBladeTetra;
import net.yiran.sbtetra.craft.SBTIngredientManager;
import net.yiran.sbtetra.item.ISlashBladeTetra;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Mixin(SlashBladeIngredient.class)
public class SlashBladeIngredientMixin extends Ingredient {
    @Shadow(remap = false)
    @Final
    private RequestDefinition request;

    @Mutable
    @Shadow(remap = false)
    @Final
    private Set<Item> items;

    @Unique
    private ItemStack[] sbt$itemsCache;

    protected SlashBladeIngredientMixin(Stream<? extends Value> p_43907_) {
        super(p_43907_);
    }

    @WrapOperation(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean ttt(Set<Item> instance, Object o, Operation<Boolean> original) {
        if (original.call(instance, o)) {
            return true;
        }
        Item item = (Item) o;
        if (Config.Server.CantWrapperItems.get().contains(ForgeRegistries.ITEMS.getKey(item).toString())) {
            return false;
        }
        return SBTIngredientManager.getItems().contains(item) && sbt$canReplaceWith();
    }

    @Override
    public ItemStack[] getItems() {
        if (this.sbt$itemsCache != null) {
            return this.sbt$itemsCache;
        }
        ItemStack[] original = super.getItems();
        List<ItemStack> result = new ArrayList<>(Arrays.asList(original));
        if (!sbt$canReplaceWith()) {
            this.sbt$itemsCache = original;
            return this.sbt$itemsCache;
        }
        for (Item sbtItem : SBTIngredientManager.getItems()) {
            if (Config.Server.SPEC.isLoaded()) {
                var key = ForgeRegistries.ITEMS.getKey(sbtItem);
                if (key != null && Config.Server.CantWrapperItems.get().contains(key.toString())) {
                    continue;
                }
            }
            ItemStack stack = sbt$createSbtCandidate(sbtItem);
            if (!stack.isEmpty() && this.request.test(stack)) {
                result.add(stack);
            }
        }
        this.sbt$itemsCache = result.toArray(new ItemStack[0]);
        return this.sbt$itemsCache;
    }

    @Unique
    private boolean sbt$canReplaceWith() {
        for (Item orig : this.items) {
            if (new ItemStack(orig).is(SlashBladeTetra.REPLACEMENT)) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private ItemStack sbt$createSbtCandidate(Item sbtItem) {
        ItemStack stack = ItemStack.EMPTY;
        if (FMLEnvironment.dist.isClient()
                && !SlashBlade.prefix("none").equals(this.request.name())
                && Minecraft.getInstance().getConnection() != null) {
            var registry = Minecraft.getInstance().getConnection().registryAccess().registryOrThrow(SlashBladeDefinition.REGISTRY_KEY);
            SlashBladeDefinition definition = registry.get(this.request.name());
            if (definition != null) {
                stack = definition.getBlade(sbtItem);
            }
        }
        if (stack.isEmpty()) {
            stack = new ItemStack(sbtItem);
        }
        ISlashBladeTetra.putDefaultModule(stack);
        this.request.initItemStack(stack);
        return stack;
    }

}