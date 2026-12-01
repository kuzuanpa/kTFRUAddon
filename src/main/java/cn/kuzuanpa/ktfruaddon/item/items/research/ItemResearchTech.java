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

package cn.kuzuanpa.ktfruaddon.item.items.research;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import gregapi.data.LH;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.List;
import gregapi.item.CreativeTab;

import static cn.kuzuanpa.ktfruaddon.ktfruaddon.MOD_ID;

public class ItemResearchTech extends ItemResearchBase {
    public ItemResearchTech() {
        super(MOD_ID, "ktfru.item.research.0");
        setCreativeTab(new CreativeTab(getUnlocalizedName(), "kTFRUAddon: Tech Research", this, (short) 0));
    }

    @Override
    public void addItems() {
        ItemList.TechResearchData0 .set(addItem(0 , "研究数据-科学",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData1 .set(addItem(1 , "研究数据-芯片基础",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData2 .set(addItem(2 , "研究数据-投影",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData3 .set(addItem(3 , "研究数据-硅理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData4 .set(addItem(4 , "研究数据-结晶器",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData5 .set(addItem(5 , "研究数据-基础电路设计",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData6 .set(addItem(6 , "研究数据-电弧处理",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData7 .set(addItem(7 , "研究数据-高压容器",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData8 .set(addItem(8 , "研究数据-电磁感应",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData9 .set(addItem(9 , "研究数据-电池原理",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData10.set(addItem(10, "研究数据-半导体制冷",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData11.set(addItem(11, "研究数据-激光基础",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData12.set(addItem(12, "研究数据-精确激光控制",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData13.set(addItem(13, "研究数据-单晶硅制造",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData14.set(addItem(14, "研究数据-低级电路设计",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData15.set(addItem(15, "研究数据-赛特斯应用",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData16.set(addItem(16, "研究数据-智能赛特斯",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData17.set(addItem(17, "研究数据-高压发电",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData18.set(addItem(18, "研究数据-光刻理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData19.set(addItem(19, "研究数据-计算机系统",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData20.set(addItem(20, "研究数据-数控车床",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData21.set(addItem(21, "研究数据-太空基础理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData22.set(addItem(22, "研究数据-火箭基础",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData23.set(addItem(23, "研究数据-空间概论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData24.set(addItem(24, "研究数据-保护气应用",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData25.set(addItem(25, "研究数据-入门计算机",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData26.set(addItem(26, "研究数据-叶片气动力学",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData27.set(addItem(27, "研究数据-原子结构",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData28.set(addItem(28, "研究数据-原子核理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData29.set(addItem(29, "研究数据-计算机T3",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData30.set(addItem(30, "研究数据-裂变控制理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData31.set(addItem(31, "研究数据-放射成像",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData32.set(addItem(32, "研究数据-电子显微技术",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData33.set(addItem(33, "研究数据-计算机T4",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData34.set(addItem(34, "研究数据-催化剂原理",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData35.set(addItem(35, "研究数据-终极塑料",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData36.set(addItem(36, "研究数据-计算机T5",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData37.set(addItem(37, "研究数据-空间站理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData38.set(addItem(38, "研究数据-微重力应用",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData39.set(addItem(39, "研究数据-宇宙辐射研究",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData40.set(addItem(40, "研究数据-计算机T6",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData41.set(addItem(41, "研究数据-硅岩性质理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData42.set(addItem(42, "研究数据-镜银应用",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData43.set(addItem(43, "研究数据-计算机T7",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData44.set(addItem(44, "研究数据-计算集群",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData45.set(addItem(45, "研究数据-实验托卡马克",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData46.set(addItem(46, "研究数据-数字建模研究",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData47.set(addItem(47, "研究数据-商用托卡马克",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData48.set(addItem(48, "研究数据-实验激光聚变",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData49.set(addItem(49, "研究数据-人工智能研究",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData50.set(addItem(50, "研究数据-量子元素制造",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData51.set(addItem(51, "研究数据-镜银量子化",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData52.set(addItem(52, "研究数据-量金应用",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData53.set(addItem(53, "研究数据-量子观测",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData54.set(addItem(54, "研究数据-量子通信",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData55.set(addItem(55, "研究数据-量子计算T1",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData56.set(addItem(56, "研究数据-跃迁理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData57.set(addItem(57, "研究数据-量子有机生产",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData58.set(addItem(58, "研究数据-量子结构理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData59.set(addItem(59, "研究数据-刻金性质", "刻金结构自保持、可寻址改写与局域隔离的研究成果；由研究完成后的打印机生成。"));
        ItemList.TechResearchData60.set(addItem(60, "研究数据-微型量子计算",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData61.set(addItem(61, "研究数据-强力物质生产", "录入研究数据库，授权装配强力物质合成炉、核尺度稳定器、约束环及亚量子束流接口。"));
        ItemList.TechResearchData62.set(addItem(62, "研究数据-强力物质理论", "核束缚响应与核尺度约束模型的研究成果，供后续强力物质生产工程使用。"));
        ItemList.TechResearchData63.set(addItem(63, "研究数据-零点场论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData64.set(addItem(64, "研究数据-零点能量生成",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData65.set(addItem(65, "研究数据-零点物质生成",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData66.set(addItem(66, "研究数据-科魔统一理论",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData67.set(addItem(67, "研究数据-无尽",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData68.set(addItem(68, "研究数据-时空计算",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData69.set(addItem(69, "研究数据-商用激光聚变",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData70.set(addItem(70, "研究数据-感应无线输电",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData71.set(addItem(71, "研究数据-量子无线输电",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData72.set(addItem(72, "研究数据-量子计算T2",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));
        ItemList.TechResearchData73.set(addItem(73, "研究数据-亚原子观测",  "spduvypsdpf9ibund9figspduvypsdpf9ibund9figspduvypsdpf9ibund9fig."));

        ItemList.TechResearchData74.set(addItem(74, "Research Print: Probe Equipment", ""));
        ItemList.TechResearchData75.set(addItem(75, "Research Print: Near-Star Navigation and Telemetry", ""));
        ItemList.TechResearchData76.set(addItem(76, "Research Print: Dyson Cloud Collection", ""));
        ItemList.TechResearchData77.set(addItem(77, "Research Print: Dyson Sphere Structural Engineering", ""));
        ItemList.TechResearchData78.set(addItem(78, "Research Print: Dyson Engineering Operations", ""));
        ItemList.TechResearchData79.set(addItem(79, "Research Print: Near-Star Residence and Research", ""));
        ItemList.TechResearchData80.set(addItem(80, "Near-Star Materials and Heat-Flow Validation Report", ""));
        ItemList.DysonResidenceRecord.set(addItem(1028, "Dyson Maintenance Platform Residence Record", ""));
        ItemList.DysonTelemetry.set(addItem(1025, "Near-Star Probe Telemetry", ""));
        ItemList.DysonCloudSurvey.set(addItem(1026, "Dyson Cloud Field Measurements", ""));

        ItemList.DysonNodeAcceptance.set(addItem(1027, "Dyson Node Acceptance Record", ""));

        ItemList.CosmicRadiationBackgroundData .set(addItem(1000, "宇宙辐射本底数据", "记录宇宙辐射本底的普通研究样本。"));
        ItemList.CosmicRadiationSpectrumData   .set(addItem(1001, "宇宙辐射能谱数据", "记录宇宙辐射能谱分布的普通研究样本。"));
        ItemList.HighEnergyCosmicParticleData  .set(addItem(1002, "高能宇宙粒子数据", "记录高能宇宙粒子事件的普通研究样本。"));
        ItemList.TokamakPlasmaData             .set(addItem(1003, "托卡马克等离子体数据", "记录磁约束等离子体状态的普通研究样本。"));
        ItemList.TokamakNeutronData            .set(addItem(1004, "托卡马克中子数据", "记录聚变中子通量的普通研究样本。"));
        ItemList.LaserFusionCompressionData    .set(addItem(1005, "激光聚变压缩数据", "记录靶丸压缩过程的普通研究样本。"));
        ItemList.LaserFusionNeutronData        .set(addItem(1006, "激光聚变中子数据", "记录激光聚变中子产额的普通研究样本。"));
        ItemList.SubquantumInterferenceData    .set(addItem(1007, "亚量子干涉数据", "记录亚量子自由度、内部耦合与异常量子态的普通研究样本。"));
        ItemList.QuarkEvidenceUp               .set(addItem(1008, "上夸克证据", "亚量子干涉中重复出现的上夸克响应。"));
        ItemList.QuarkEvidenceDown             .set(addItem(1009, "下夸克证据", "亚量子干涉中重复出现的下夸克响应。"));
        ItemList.QuarkEvidenceStrange          .set(addItem(1010, "奇夸克证据", "亚量子干涉中重复出现的奇夸克响应。"));
        ItemList.QuarkEvidenceCharm            .set(addItem(1011, "粲夸克证据", "亚量子干涉中重复出现的粲夸克响应。"));
        ItemList.QuarkEvidenceBottom           .set(addItem(1012, "底夸克证据", "亚量子干涉中重复出现的底夸克响应。"));
        ItemList.QuarkEvidenceTop              .set(addItem(1013, "顶夸克证据", "亚量子干涉中重复出现的顶夸克响应。"));
        ItemList.LightQuarkCouplingSample      .set(addItem(1014, "轻夸克耦合体", "上、下、奇三种夸克响应形成的稳定耦合样本。"));
        ItemList.HeavyQuarkCouplingSample      .set(addItem(1015, "重夸克耦合体", "粲、底、顶三种夸克响应形成的稳定耦合样本。"));

        ItemList.EtchedGoldMarkedSample       .set(addItem(1016, "基准刻痕试样", "已写入基准刻痕的刻金试样；在亚量子干涉仪中撤去样品维持场并重新读出。"));
        ItemList.EtchedGoldRetentionSample    .set(addItem(1017, "保持性验证试样", "撤去样品维持场后仍可读出刻痕；下一步在亚量子干涉仪中进行定点改写。"));
        ItemList.EtchedGoldAddressedSample    .set(addItem(1018, "寻址验证试样", "指定刻痕已被单独改写；下一步在亚量子干涉仪中施加扰动并复查相邻刻痕。"));
        ItemList.EtchedGoldVerifiedSample     .set(addItem(1019, "刻金性质验证试样", "已完成结构保持、定点改写与扰动隔离测试；交电子显微镜复核刻金性质研究。"));
        ItemList.EtchedGoldRetentionData      .set(addItem(1020, "刻金结构保持记录", "记录撤去样品维持场后的刻痕读出结果；交研究物品台用于刻金性质研究。"));
        ItemList.EtchedGoldAddressingData     .set(addItem(1021, "刻金寻址改写记录", "记录指定刻痕改写与其他位置的对照结果；交研究物品台用于刻金性质研究。"));
        ItemList.EtchedGoldIsolationData      .set(addItem(1022, "刻金局域隔离记录", "记录局部扰动后相邻刻痕的复查结果；交研究物品台用于刻金性质研究。"));

        ItemList.NuclearBindingResponseData    .set(addItem(1023, "核束缚响应记录", "以刻金为结构基准观测质子与中子的核束缚响应；提交研究物品台用于强力物质理论。"));
        ItemList.NuclearScaleConfinementData   .set(addItem(1024, "核尺度约束记录", "记录刻金基准上的核尺度约束响应；结合时空计算建立强力物质的约束模型。"));

        ItemList.TechResearchData  .set(addItem(32766, "Common Research Data",  "A common data, You shouldn't get this."));
    }

    @Override
    public byte getTreeId() {
        return 0;
    }
    @Override public void addAdditionalToolTips(List<String> lines, EntityPlayer player, ItemStack stack, boolean debug) {
        super.addAdditionalToolTips(lines, player, stack, debug);
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey("dysonStar", 3)) return;
        if (tag.hasKey("dysonFieldData", 9)) {
            net.minecraft.nbt.NBTTagList data = tag.getTagList("dysonFieldData", 10);
            long eu = 0;
            for (int i = 0; i < data.tagCount(); i++) eu += data.getCompoundTagAt(i).getLong("eu");
            lines.add(String.format(LH.get("ktfru.dyson.field.report"), data.tagCount(), eu));
        }
        lines.add(String.format(LH.get("ktfru.dyson.star_id"), tag.getInteger("dysonStar")));
        if ((stack.getItemDamage() == 1023 || stack.getItemDamage() == 1025)) {
            lines.add(String.format(LH.get("ktfru.dyson.telemetry.tooltip"), tag.getLong("dysonFlight")));
        } else if (tag.hasKey("dysonResidence", 10)) {
            NBTTagCompound record = tag.getCompoundTag("dysonResidence");
            lines.add(String.format(LH.get("ktfru.dyson.ops.residence"), record.getLong("suitTicks"), record.getLong("sealedTicks"), record.getInteger("pressure"), record.getDouble("waste")));
        } else if (tag.hasKey("dysonNode", 3)) {
            int node = tag.getInteger("dysonNode");
            lines.add(String.format(LH.get("ktfru.dyson.acceptance.tooltip"), node % 16, node / 16));
        } else if ((stack.getItemDamage() == 1024 || stack.getItemDamage() == 1026) && tag.hasKey("dysonSurvey", 10)) {
            NBTTagCompound survey = tag.getCompoundTag("dysonSurvey");
            lines.add(String.format(LH.get("ktfru.dyson.survey.power"), survey.getDouble("light"), survey.getLong("eu")));
            lines.add(String.format(LH.get("ktfru.dyson.survey.sails"), survey.getDouble("active"), survey.getDouble("lost")));
        }
    }
}
