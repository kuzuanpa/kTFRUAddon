/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */



package cn.kuzuanpa.ktfruaddon.api.tile.util;

public final class kTileNBT {
    public static final String MAX_TIME = "ktfru.nbt.energy.maxtime";
    public static final String TIME_GAIN_RATE = "ktfru.nbt.energy.timegainrate";
    public static final String TIME_REMAINING = "ktfru.nbt.energy.timeremaining";
    public static final String WORKING_MODE = "ktfru.nbt.energy.working_mode";
    public static final String LOSS_PERCENT ="ktfru.nbt.lossRate";
    /** GT 配方机器在最高输入电压下每刻可接收的电流数，默认 1。 */
    public static final String MAX_AMPERE="ktfru.nbt.maxAmpere";
    public static final String CRUCIBLE_MODEL_TIMER ="ktfru.nbt.machine.cruciblemodel.timer";
    public static final String MAX_RANGE ="ktfru.nbt.machine.range";
    public static final String INTERVAL ="ktfru.nbt.machine.interval";
    public static final String MAX_LAYER ="ktfru.nbt.machine.layer";
    public static final String LIQUID_CATALYST_REQUIRED ="ktfru.nbt.machine.liquid_catalyst.required";
    public static final String SPEED ="ktfru.nbt.machine.speed";
    public static final String MINER_MAX_HARDNESS="ktfru.nbt.machine.miner.hardness";
    /**Ordinal of the {@link cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower} a wireless compute part deals in.**/
    public static final String COMPUTE_POWER_TYPE ="ktfru.nbt.computePower.type";
    /**Maximum amount of Compute Power a wireless compute part can hand to its host multiblock.**/
    public static final String COMPUTE_POWER_MAX_PROVIDED ="ktfru.nbt.computePower.maxProvided";
    /**Extra fraction of the actually requested Compute Power that a wireless compute part also consumes. 0.5 means +50%.**/
    public static final String COMPUTE_POWER_LOSS_RATE ="ktfru.nbt.computePower.lossRate";
    /**Fixed Compute Power demand of a machine, part of its registry NBT. Empty list means no requirement.**/
    public static final String COMPUTE_POWER_REQUIRED ="ktfru.nbt.computePower.required";
    /**Whether the player switched a machine on, that is whether it wants compute power (R15).**/
    public static final String COMPUTE_POWER_ACTIVE ="ktfru.nbt.computePower.active";
}
