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

package cn.kuzuanpa.ktfruaddon.api.research.task;

import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface IResearchTask {
    default boolean isCompleted() {return getRequiredProgress() <= getProgress(); }
    long getRequiredProgress();
    long getProgress();
    /**@return amount consumed**/
    long tryPromoteProgress(@Nullable Object consumed, boolean dryRun);
    void setProgress(long progress);
    ItemStack getIcon();
    /** Unique within a project, shared by saved progress and client synchronization. */
    String getIdentifier();
    default String getLegacyIdentifier() {return getIdentifier();}
    String getDesc();
}
