package zombie.characters;

import zombie.iso.IsoMovingObject;
import zombie.iso.Vector2;
import zombie.vehicles.BaseVehicle;

public abstract class IsoGameCharacter extends IsoMovingObject {
    public final boolean[] isVisibleToPlayer = new boolean[4];
    public CharacterInputMode getInputMode() { throw new UnsupportedOperationException("reference stub"); }
    public int getJoypadBind() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.component.CharacterInputComponent getCharacterInputComponent() { throw new UnsupportedOperationException("reference stub"); }
    public void setAttackTargetSquare(zombie.iso.IsoGridSquare square) { throw new UnsupportedOperationException("reference stub"); }
    public void addBlood(zombie.characterTextures.BloodBodyPartType part, boolean scratched, boolean bitten, boolean allLayers) { throw new UnsupportedOperationException("reference stub"); }
    public Vector2 getForwardDirection() { throw new UnsupportedOperationException("reference stub"); }
    public float getDotWithForwardDirection(float x, float y) { throw new UnsupportedOperationException("reference stub"); }
    public float getDetectionRange() { throw new UnsupportedOperationException("reference stub"); }
    public float getWornItemsVisionModifier() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.iso.Vector2 getAnimForwardDirection(zombie.iso.Vector2 out) { throw new UnsupportedOperationException("reference stub"); }
    public void setForwardDirection(Vector2 direction) { throw new UnsupportedOperationException("reference stub"); }
    public boolean isAiming() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isAlive() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isPerformingGrappleAnimation() { throw new UnsupportedOperationException("reference stub"); }
    public float getAimOriginPosX() { throw new UnsupportedOperationException("reference stub"); }
    public float getAimOriginPosY() { throw new UnsupportedOperationException("reference stub"); }
    public float getAimOriginPosZ() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isSneaking() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isSitOnGround() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.iso.IsoObject getSitOnFurnitureObject() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isSittingOnFurniture() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.core.skinnedmodel.animation.AnimationPlayer getAnimationPlayer() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isAsleep() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isDead() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isOnDeathDone() { throw new UnsupportedOperationException("reference stub"); }
    public IsoGameCharacter getReanimatedCorpse() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.WornItems.WornItems getWornItems() { throw new UnsupportedOperationException("reference stub"); }
    public BaseVehicle getVehicle() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isAimingFirearmEquipped() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isKnockedDown() { throw new UnsupportedOperationException("reference stub"); }
    public float getHealth() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.inventory.InventoryItem getPrimaryHandItem() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.inventory.ItemContainer getInventory() { throw new UnsupportedOperationException("reference stub"); }
    public void teleportTo(float x, float y, float z) { throw new UnsupportedOperationException("reference stub"); }
    public void setPrimaryHandItem(zombie.inventory.InventoryItem item) { throw new UnsupportedOperationException("reference stub"); }
    public void setSecondaryHandItem(zombie.inventory.InventoryItem item) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.inventory.InventoryItem getSecondaryHandItem() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isSprinting() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isRunning() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isDraggingCorpse() { throw new UnsupportedOperationException("reference stub"); }
    public final boolean isFemale() { throw new UnsupportedOperationException("reference stub"); }
    public String GetVariable(String name) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.core.skinnedmodel.advancedanimation.IAnimationVariableSlot setVariable(String name, String value) { throw new UnsupportedOperationException("reference stub"); }
    public String getVariableString(String name) { throw new UnsupportedOperationException("reference stub"); }
    public java.util.Stack<zombie.characters.CharacterTimedActions.BaseAction> getCharacterActions() { throw new UnsupportedOperationException("reference stub"); }
    public final boolean isFalling() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isCurrentState(zombie.ai.State state) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.ai.State getCurrentState() { throw new UnsupportedOperationException("reference stub"); }
    public String getHitReaction() { throw new UnsupportedOperationException("reference stub"); }
    public boolean hasAnimationPlayer() { throw new UnsupportedOperationException("reference stub"); }
    public void setSceneCulled(boolean culled) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.core.skinnedmodel.advancedanimation.AdvancedAnimator getAdvancedAnimator() { throw new UnsupportedOperationException("reference stub"); }
    public int getLastHitCount() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isInvisible() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.BodyDamage.BodyDamage getBodyDamage() { throw new UnsupportedOperationException("reference stub"); }
    public void setAvoidDamage(boolean on) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.core.physics.BallisticsController getBallisticsController() { throw new UnsupportedOperationException("reference stub"); }
    public java.util.ArrayList<zombie.inventory.InventoryItem> getActiveLightItems(java.util.ArrayList<zombie.inventory.InventoryItem> into) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.Stats getStats() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.Moodles.Moodles getMoodles() { throw new UnsupportedOperationException("reference stub"); }
    public float getWornItemsVisionMultiplier() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.inventory.types.HandWeapon getAttackingWeapon() { throw new UnsupportedOperationException("reference stub"); }
    public void ensureNotInVehicle() { throw new UnsupportedOperationException("reference stub"); }
    public void PlayAnim(String name) { throw new UnsupportedOperationException("reference stub"); }
    public final void Kill(IsoGameCharacter killer, zombie.inventory.types.HandWeapon weapon, boolean gory, CharacterDiedListener listener) { throw new UnsupportedOperationException("reference stub"); }
    public void setHealth(float health) { throw new UnsupportedOperationException("reference stub"); }
    public boolean isOnKillDone() { throw new UnsupportedOperationException("reference stub"); }
    public void setOnKillDone(boolean done) { throw new UnsupportedOperationException("reference stub"); }
    public void setOnDeathDone(boolean done) { throw new UnsupportedOperationException("reference stub"); }
    public void setDeathDragDown(boolean dragged) { throw new UnsupportedOperationException("reference stub"); }
    public void setAttackedBy(IsoGameCharacter by) { throw new UnsupportedOperationException("reference stub"); }
    public void setKnockedDown(boolean down) { throw new UnsupportedOperationException("reference stub"); }
    public void setHitReaction(String reaction) { throw new UnsupportedOperationException("reference stub"); }
    public void setBumpType(String type) { throw new UnsupportedOperationException("reference stub"); }
    public void setPlayingDeathSound(boolean playing) { throw new UnsupportedOperationException("reference stub"); }
    public void setDefaultState() { throw new UnsupportedOperationException("reference stub"); }
    public void resetModelNextFrame() { throw new UnsupportedOperationException("reference stub"); }
    public void StopAllActionQueue() { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.action.ActionContext getActionContext() { throw new UnsupportedOperationException("reference stub"); }
    public void clearVariables() { throw new UnsupportedOperationException("reference stub"); }
    public void clearWornItems() { throw new UnsupportedOperationException("reference stub"); }
    public void setWornItem(zombie.scripting.objects.ItemBodyLocation location, zombie.inventory.InventoryItem item) { throw new UnsupportedOperationException("reference stub"); }
    public zombie.characters.AttachedItems.AttachedItems getAttachedItems() { throw new UnsupportedOperationException("reference stub"); }
    public java.util.List<String> getKnownRecipes() { throw new UnsupportedOperationException("reference stub"); }
    private java.util.ArrayList<Object> readBooks;
    public boolean isRecipeActuallyKnown(String recipe) { throw new UnsupportedOperationException("reference stub"); }
}
