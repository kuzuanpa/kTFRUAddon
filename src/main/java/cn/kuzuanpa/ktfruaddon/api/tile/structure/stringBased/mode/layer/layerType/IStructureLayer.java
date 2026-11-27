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

package cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.layerType;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import net.minecraft.util.ChunkCoordinates;

public interface IStructureLayer {
    public int validate(StructureContext ctx, StructureContext.Axis axis, int baseX, int baseY, int baseZ);
    default void visitLayout(StructureContext ctx, StructureContext.Axis axis, int repeats, IStringBaseStructure.LayoutVisitor visitor) {
        throw new UnsupportedOperationException(getClass().getName() + " does not expose a concrete layer");
    }
    default IStringBaseStructure.LayoutCursor openLayout(StructureContext ctx, StructureContext.Axis axis, int repeats,
                                                        IStringBaseStructure.LayoutVisitor visitor) {
        return () -> {
            visitLayout(ctx, axis, repeats, visitor);
            return false;
        };
    }
    public void setStructure(IStringBaseStructure structure);
    public ChunkCoordinates getSize();
    default void setExtraData(String data){}
    default String getExtraDataDesc(){return null;};
}
