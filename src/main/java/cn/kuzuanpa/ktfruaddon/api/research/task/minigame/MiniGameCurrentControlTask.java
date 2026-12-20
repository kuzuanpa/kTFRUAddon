/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

package cn.kuzuanpa.ktfruaddon.api.research.task.minigame;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchGameTypes;
import cn.kuzuanpa.ktfruaddon.api.research.task.IResearchTask;
import gregapi.data.LH;
import net.minecraft.item.ItemStack;

public class MiniGameCurrentControlTask implements IResearchTask {
    public long requiredAmount;
    public long finishedCount;
    public MiniGameCurrentControlTask(long requiredAmount) {
        this.requiredAmount = requiredAmount;
    }
    @Override
    public long getRequiredProgress() {
        return requiredAmount;
    }

    @Override
    public long getProgress() {
        return finishedCount;
    }

    @Override
    public long tryPromoteProgress(Object consume, boolean dryRun) {
        if (!(consume instanceof Number)) return 0;
        long consumeAmount = Math.min(Math.max(0L, ((Number) consume).longValue()), requiredAmount - finishedCount);
        if(!dryRun)finishedCount += consumeAmount;
        return consumeAmount;
    }

    @Override
    public void setProgress(long progress) {
        finishedCount = progress;
    }

    @Override
    public ItemStack getIcon() {
        return null;
    }

    @Override
    public String getIdentifier() {
        return "game:" + ResearchGameTypes.CurrentControl.name();
    }

    @Override
    public String getLegacyIdentifier() {
        return String.valueOf(ResearchGameTypes.CurrentControl.ordinal());
    }

    @Override
    public String getDesc() {
        return String.format(LH.get("ktfru.research.task.minigame.current"), requiredAmount);
    }
}
