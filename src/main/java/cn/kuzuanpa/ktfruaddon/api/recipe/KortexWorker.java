package cn.kuzuanpa.ktfruaddon.api.recipe;

import cn.kuzuanpa.ktfruaddon.api.code.StateMgr;
import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.fluid.FluidTankGT;
import gregapi.recipes.Recipe;
import gregapi.recipes.Recipe.RecipeMap;
import gregapi.util.ST;
import gregapi.util.UT;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static gregapi.data.CS.*;

/** cortex, 大脑皮层，这是一个封装了配方运行逻辑，方便各种机器运行各自的配方的配方执行单元**/
public class KortexWorker {
    public final boolean isInstant;
    public final int id;
    public final RecipeMap recipeMap;
    public final IKortexHandler machine;

    public FluidTankGT[] fluidInputs = ZL_FT, fluidOutputs = ZL_FT;
    public ItemStack[] itemInputs = ZL_IS, itemOutputs = ZL_IS;

    /**This is only used to display, inner logic doesn't use this**/
    public StateMgr mState = new StateMgr();
    public static final byte STATE_NO_RECIPE =0, STATE_ITEM_SHORTAGE=1, STATE_FLUID_SHORTAGE=2, STATE_ENERGY_SHORTAGE=3, STATE_OUTPUT_BLOCKED_FLUID=4, STATE_OUTPUT_BLOCKED_ITEM=5, STATE_OUTPUT_BLOCKED_ENERGY=6, STATE_RUNNING=7, STATE_MACHINE_LIMITED=8;
    protected boolean outputBlocked = false, resetProgressWhenPowerLost = true, consumeInputsOnFinish = false, progressDrivenExternally = false;
    protected long maxProgressPerTick = Long.MAX_VALUE;
    public long mEnergyStored = 0, mEnergyCapacity = 0, mProgress = 0, mMaxProgress = 0, mCurrentParallel = 0, mRecipeEUt = 0, mInputTankSize = 16000,mOutputTankSize = 16000;
    public int mOverclockingLoss = 8;
    protected ItemStack[] mRecipeOutputItems = ZL_IS;
    protected FluidStack[] mRecipeOutputFluids = ZL_FS;

    protected Recipe lastRecipe = null;
    private long lastRunTick = Long.MIN_VALUE, lastSuccessTick = Long.MIN_VALUE;

    public boolean isRunningNow() {
        return machine.getWorld() != null && machine.getWorld().getTotalWorldTime() - lastRunTick >= 0
                && machine.getWorld().getTotalWorldTime() - lastRunTick <= 1
                && mState.is(STATE_RUNNING) && (hasActiveRecipe() || didFinishThisTick());
    }
    public boolean didFinishThisTick() {
        return machine.getWorld() != null && lastSuccessTick == machine.getWorld().getTotalWorldTime();
    }

    public KortexWorker(IKortexHandler machine, int id, RecipeMap recipeMap, boolean isInstant) {
        this.recipeMap = recipeMap;
        this.isInstant = isInstant;
        this.machine = machine;
        this.id = id;
        setItemSlotsCount(recipeMap.mInputItemsCount, recipeMap.mOutputItemsCount);
        setFluidSlotCount(recipeMap.mInputFluidCount, recipeMap.mOutputFluidCount);
    }
    public KortexWorker(IKortexHandler machine, RecipeMap recipeMap){
        this(machine,0,recipeMap,false);
    }
    public KortexWorker setItemSlotsCount(int input, int output){
        itemInputs=new ItemStack[input];
        itemOutputs=new ItemStack[output];
        return this;
    }
    public KortexWorker setFluidSlotCount(int input, int output){
        fluidInputs=new FluidTankGT[input];
        fluidOutputs=new FluidTankGT[output];
        for (int i = 0; i < fluidInputs.length; i++) fluidInputs[i] = new FluidTankGT().setCapacity(mInputTankSize);
        for (int i = 0; i < fluidOutputs.length; i++) fluidOutputs[i] = new FluidTankGT().setCapacity(mOutputTankSize);
        return this;
    }
    public KortexWorker setTankSize(long input, long output){
        mInputTankSize = input;
        mOutputTankSize = output;
        return this;
    }
    public KortexWorker setEnergyCapacity(long capacity){
        this.mEnergyCapacity = capacity;
        return this;
    }
    public KortexWorker dontResetProgressWhenPowerLost(){
        resetProgressWhenPowerLost = false;
        return this;
    }
    public KortexWorker consumeInputsOnFinish(){
        consumeInputsOnFinish = true;
        return this;
    }
    /** The machine advances {@link #mProgress} itself; the worker only matches inputs, starts and finishes the recipe. **/
    public KortexWorker setProgressDrivenExternally(){
        progressDrivenExternally = true;
        return this;
    }
    public KortexWorker setMaxProgressPerTick(long aMaxProgressPerTick){
        maxProgressPerTick = Math.max(1L, aMaxProgressPerTick);
        return this;
    }
    public KortexWorker setOverclockingLoss(int aLoss) {
        mOverclockingLoss = Math.max(1, aLoss);
        return this;
    }
    public boolean isOverclockingApplicable() {
        return !isInstant && !progressDrivenExternally;
    }
    public void addOverclockingToolTip(List<String> aList) {
        if (!isOverclockingApplicable()) return;
        float speed = 4F / mOverclockingLoss;
        String value = speed == (int)speed ? Integer.toString((int)speed) : String.format("%.2f", speed);
        aList.add(LH.Chat.YELLOW + LH.get(I18nHandler.OVERCLOCKING_SPEED) + ": " + value + "x");
    }
    public boolean hasActiveRecipe(){
        return mMaxProgress > 0;
    }
    public boolean hasEnergyForNextTick(){
        return mRecipeEUt * mCurrentParallel <= mEnergyStored;
    }
    public boolean hasActiveRecipeInputs(){
        return lastRecipe != null && lastRecipe.isRecipeInputEqual(false, false, fluidInputs, itemInputs);
    }
    public Recipe findRecipe(){
        return recipeMap.findRecipe(machine, lastRecipe, F, Integer.MAX_VALUE, machine.getSpecialSlot(id), fluidInputs, itemInputs);
    }
    public boolean canStartRecipe(){
        if (hasActiveRecipe()) return true;
        Recipe recipe = findRecipe();
        if (recipe == null || recipe.mDuration <= 0) return false;
        long duration = getOverclockedDuration(recipe);
        return calculateParallelAndConsume(recipe, recipe.mEUt, duration, machine.getMaxParallel(id, recipe.mEUt, duration), false) > 0;
    }
    public ItemStack[] getRecipeOutputItems(){
        return mRecipeOutputItems;
    }
    public void run() {
        if (machine.getWorld() != null) lastRunTick = machine.getWorld().getTotalWorldTime();
        if(outputBlocked){
            machine.receiveOutputs(fluidOutputs, itemOutputs);
            outputBlocked = checkOutputBlocked();
            return;
        }
        if (mMaxProgress <= 0) mState.set(tryStartNewRecipe());

        if (!hasActiveRecipe()) return;
        if (progressDrivenExternally) {
            if (mMaxProgress > 0 && mProgress >= mMaxProgress) finishRecipe();
        } else if (mProgress < mMaxProgress) updateProgress();
        else finishRecipe();
    }

    public boolean checkOutputBlocked(){
        if (mEnergyStored > mEnergyCapacity) {
            mState.set(STATE_OUTPUT_BLOCKED_ENERGY);
            return true;
        }
        if (!Arrays.stream(fluidOutputs).allMatch(FluidTankGT::isEmpty)){
            mState.set(STATE_OUTPUT_BLOCKED_FLUID);
            return true;
        }
        if (!Arrays.stream(itemOutputs).allMatch(Objects::isNull)) {
            mState.set(STATE_OUTPUT_BLOCKED_ITEM);
            return true;
        }
        return false;
    }
    private byte tryStartNewRecipe() {
        Recipe recipe = recipeMap.findRecipe(machine, lastRecipe, F, Integer.MAX_VALUE, machine.getSpecialSlot(id), fluidInputs, itemInputs);
        if (recipe == null || recipe.mDuration <= 0) return STATE_NO_RECIPE;

        lastRecipe = recipe;
        long duration = getOverclockedDuration(recipe);
        int parallel = calculateParallelAndConsume(recipe, recipe.mEUt, duration, machine.getMaxParallel(id, recipe.mEUt, duration), !consumeInputsOnFinish);

        if (parallel <= 0) return mState.get();

        this.mRecipeEUt = recipe.mEUt;
        this.mMaxProgress = duration;
        this.mProgress = 0;
        this.mCurrentParallel = parallel;
        cacheRecipeOutputs(recipe, parallel);

        machine.onRecipeStart(id, mRecipeEUt, mMaxProgress, mCurrentParallel);

        if (isInstant) {
            mEnergyStored -= mRecipeEUt * mCurrentParallel * mMaxProgress;
            mProgress = mMaxProgress;
        }
        return STATE_RUNNING;
    }

    public long injectEnergy(long amount){
        long injected = Math.min(mEnergyCapacity-mEnergyStored, amount);
        mEnergyStored += injected;
        return injected;
    }

    private int calculateParallelAndConsume(Recipe aRecipe, long aEUT, long aDuration, int aMaxParallel, boolean aConsume) {
        if(aMaxParallel <= 0){
            mState.set(STATE_MACHINE_LIMITED);
            return 0;
        }
        int rPossibleParallel = aMaxParallel;
        if (!progressDrivenExternally) {
            //If consuming, quota = stored; If generating, quota = space left;
            long energyQuota = aEUT >0 ? mEnergyStored : mEnergyCapacity - mEnergyStored;
            rPossibleParallel = (int) Math.min(aMaxParallel, Math.floorDiv(energyQuota, Math.abs(isInstant? aEUT * aDuration : aEUT)));// energy parallel limit
            if(rPossibleParallel <= 0){
                mState.set(aEUT >0?STATE_ENERGY_SHORTAGE:STATE_OUTPUT_BLOCKED_ENERGY);
                return 0;
            }
        }
        //calculate fluid parallel limit
        if (aRecipe.mFluidInputs != null) for (FluidStack recipeFluid : aRecipe.mFluidInputs) {
            if (recipeFluid == null || recipeFluid.amount <= 0) continue;
            long totalAvailable = 0;
            for (FluidTankGT tank : fluidInputs) if (!tank.isEmpty() && FL.equal(tank.getFluid(),recipeFluid)) {
                totalAvailable += tank.amount();
            }
            rPossibleParallel = (int) Math.min(rPossibleParallel, totalAvailable / recipeFluid.amount);
            if (rPossibleParallel <= 0) {
                mState.set(STATE_FLUID_SHORTAGE);
                return 0;
            }
        }

        //calculate item parallel limit
        if (aRecipe.mInputs != null) for (ItemStack recipeStack : aRecipe.mInputs) {
            if (recipeStack == null || recipeStack.stackSize <= 0) continue;
            long totalAvailable = 0;
            for (ItemStack invStack : itemInputs) if (isItemStackEqual(recipeStack, invStack)) {
                totalAvailable += invStack.stackSize;
            }
            rPossibleParallel = (int) Math.min(rPossibleParallel, totalAvailable / recipeStack.stackSize);
            if (rPossibleParallel <= 0) {
                mState.set(STATE_ITEM_SHORTAGE);
                return 0;
            }
        }

        if (!aConsume) return rPossibleParallel;

        consumeRecipeInputs(aRecipe, rPossibleParallel);
        return rPossibleParallel;
    }
    private int getOverclockingLevels(Recipe aRecipe) {
        if (!isOverclockingApplicable() || aRecipe.mEUt <= 0) return 0;
        long available = Math.min(mEnergyStored, mEnergyCapacity);
        long eut = aRecipe.mEUt;
        int levels = 0;
        while (eut <= available / 4) {
            eut *= 4;
            levels++;
        }
        return levels;
    }
    private long getOverclockedDuration(Recipe aRecipe) {
        // Keep the recipe's EUt as the running minimum. Only the progress duration is penalized.
        long duration = aRecipe.mDuration;
        for (int i = getOverclockingLevels(aRecipe); i > 0; i--) duration = Math.max(1, UT.Code.units(duration, 4, mOverclockingLoss, T));
        return duration;
    }
    private void consumeRecipeInputs(Recipe aRecipe, int aParallel) {
        if (aRecipe.mFluidInputs != null) for (FluidStack recipeFluid : aRecipe.mFluidInputs) {
            if (recipeFluid == null) continue;
            long amountToDrain = (long) recipeFluid.amount * aParallel;
            for (FluidTankGT tank : fluidInputs) {
                if (tank.isEmpty() || !FL.equal(tank.getFluid(), recipeFluid)) continue;

                amountToDrain -= tank.remove(amountToDrain);
                if (amountToDrain <= 0) break;
            }
        }
        if (aRecipe.mInputs != null) for (ItemStack recipeStack : aRecipe.mInputs) {
            if (recipeStack == null) continue;
            int amountToRemove = recipeStack.stackSize * aParallel;
            for (int i = 0; i < itemInputs.length; i++) {
                ItemStack invStack = itemInputs[i];
                if (!ST.equal(recipeStack, invStack, T)) continue;

                int canRemove = Math.min(amountToRemove, invStack.stackSize);
                invStack.stackSize -= canRemove;
                if(invStack.stackSize <= 0) itemInputs[i] = null;
                amountToRemove -= canRemove;
                if (amountToRemove <= 0) break;
            }
        }
    }
    private void updateProgress() {
        long requiredPerTick = mRecipeEUt * mCurrentParallel;

        if (mEnergyStored < requiredPerTick) {
            if(resetProgressWhenPowerLost) mProgress = 0;
            mState.set(STATE_ENERGY_SHORTAGE);
            return;
        }
        long speed = Math.min(Math.min(mEnergyStored / requiredPerTick, maxProgressPerTick), mMaxProgress - mProgress);

        if (speed <= 0) return;
        mState.set(STATE_RUNNING);
        mEnergyStored -= speed * requiredPerTick;
        mProgress += speed;
    }

    private void cacheRecipeOutputs(Recipe recipe, int parallel) {
        if (recipe.mOutputs != null) {
            mRecipeOutputItems = new ItemStack[recipe.mOutputs.length];
            for (int i = 0; i < recipe.mOutputs.length; i++) if (recipe.mOutputs[i] != null) {
                mRecipeOutputItems[i] = ST.copy(recipe.mOutputs[i]);
                mRecipeOutputItems[i].stackSize *= parallel;
            }
        }
        if (recipe.mFluidOutputs != null) {
            mRecipeOutputFluids = new FluidStack[recipe.mFluidOutputs.length];
            for (int i = 0; i < recipe.mFluidOutputs.length; i++) if (recipe.mFluidOutputs[i] != null){
                mRecipeOutputFluids[i] = recipe.mFluidOutputs[i].copy();
                mRecipeOutputFluids[i].amount *= parallel;
            }
        }
    }

    private void finishRecipe() {
        if (machine.getWorld() != null) lastSuccessTick = machine.getWorld().getTotalWorldTime();
        if (consumeInputsOnFinish && lastRecipe != null) consumeRecipeInputs(lastRecipe, (int)mCurrentParallel);
        for (int i = 0; i < mRecipeOutputFluids.length && i < fluidOutputs.length; i++) {
            if (mRecipeOutputFluids[i] != null && fluidOutputs[i] != null) fluidOutputs[i].fill(mRecipeOutputFluids[i]);
        }
        for (int i = 0; i < mRecipeOutputItems.length && i < itemOutputs.length; i++) {
            ItemStack tOutput = mRecipeOutputItems[i];
            if (tOutput == null) continue;
            if (itemOutputs[i] == null) itemOutputs[i] = tOutput;
            else if (ST.equal(itemOutputs[i], tOutput, T)) itemOutputs[i].stackSize += tOutput.stackSize;
            else itemOutputs[i] = tOutput;
        }
        machine.onRecipeFinish(id, mRecipeEUt, mMaxProgress, mCurrentParallel);
        resetStatus();
        machine.receiveOutputs(fluidOutputs, itemOutputs);
        outputBlocked = checkOutputBlocked();
    }

    public void resetStatus() {
        mProgress = mMaxProgress = mCurrentParallel = 0;
        mRecipeEUt = 0;
        mRecipeOutputItems = ZL_IS;
        mRecipeOutputFluids = ZL_FS;
    }
    /**itemToCheck.nbt is ignored if itemInRecipe.nbt == null**/
    public static boolean isItemStackEqual(ItemStack itemInRecipe, ItemStack itemToCheck) {
        if(itemInRecipe == null || itemToCheck == null)return false;
        return Objects.equals(itemInRecipe.getItem(), itemToCheck.getItem()) &&
                itemInRecipe.getItemDamage() == itemToCheck.getItemDamage() &&
                !itemInRecipe.hasTagCompound() || Objects.equals(itemInRecipe.getTagCompound(), itemToCheck.getTagCompound());
    }

    public String getLocalizedState(){
        return LH.get("ktfru.text.kortex.state."+mState.get());
    }

    public void onPlayerRightClick(EntityPlayer player){
        if (player == null) return;
        if (MachineControl.onFishRightClick(machine, player)) return;
        ItemStack item = player.getCurrentEquippedItem();
        if (item == null) return;
        String tName = ST.regName(item);
        if (tName != null && (tName.contains("shark") || tName.contains("fish"))) {
            player.addChatMessage(new ChatComponentText("Kortex"+LH.get(LH.STATE)+": "+ getLocalizedState()));
        }
    }

    public void writeToNBT(NBTTagCompound aNBT) {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setLong("rEnergy", mEnergyStored);
        nbt.setLong("rEUt", mRecipeEUt);
        nbt.setLong("rProg", mProgress);
        nbt.setLong("rMax", mMaxProgress);
        nbt.setLong("rPara", mCurrentParallel);
        nbt.setInteger("oLoss", mOverclockingLoss);

        if (mRecipeOutputItems.length > 0) {
            NBTTagList list = new NBTTagList();
            for (ItemStack s : mRecipeOutputItems) if (s != null) list.appendTag(ST.save(s));
            nbt.setTag("rItems", list);
        }
        if (mRecipeOutputFluids.length > 0) {
            NBTTagList list = new NBTTagList();
            for (FluidStack s : mRecipeOutputFluids) if (s != null) list.appendTag(FL.save(s));
            nbt.setTag("rFluids", list);
        }
        aNBT.setTag("kortex"+id, nbt);
    }

    public void readFromNBT(NBTTagCompound aNBT) {
        NBTTagCompound nbt = aNBT.getCompoundTag("kortex"+id);
        mEnergyStored = nbt.getLong("rEnergy");
        mRecipeEUt = nbt.getLong("rEUt");
        mProgress = nbt.getLong("rProg");
        mMaxProgress = nbt.getLong("rMax");
        mCurrentParallel = nbt.getLong("rPara");
        if (aNBT.hasKey(NBT_OVERCLOCKING_LOSS)) mOverclockingLoss = Math.max(1, aNBT.getInteger(NBT_OVERCLOCKING_LOSS));
        else if (nbt.hasKey("oLoss")) mOverclockingLoss = Math.max(1, nbt.getInteger("oLoss"));

        if (nbt.hasKey("rItems")) {
            NBTTagList list = nbt.getTagList("rItems", Constants.NBT.TAG_COMPOUND);
            mRecipeOutputItems = new ItemStack[list.tagCount()];
            for (int i = 0; i < list.tagCount(); i++) mRecipeOutputItems[i] = ST.load(list.getCompoundTagAt(i));
        }
        if (nbt.hasKey("rFluids")) {
            NBTTagList list = nbt.getTagList("rFluids", Constants.NBT.TAG_COMPOUND);
            mRecipeOutputFluids = new FluidStack[list.tagCount()];
            for (int i = 0; i < list.tagCount(); i++) mRecipeOutputFluids[i] = FL.load(list.getCompoundTagAt(i));
        }
    }
}
