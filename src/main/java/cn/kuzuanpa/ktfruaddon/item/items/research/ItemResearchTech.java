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
    private static final int BLANK_PLATE = 1040, IMPRINT = 1041;

    public ItemResearchTech() {
        super(MOD_ID, "ktfru.item.research.0");
        setCreativeTab(new CreativeTab(getUnlocalizedName(), "kTFRUAddon: Tech Research", this, (short) 0));
    }

    @Override
    public void addItems() {
        ItemList.TechResearchData0 .set(addItem(0 , "Research Data - Science", "Records the basic principles behind the first experiments in electronics and optics."));
        ItemList.TechResearchData1 .set(addItem(1 , "Research Data - Chip Fundamentals", "Designs for silicon integrated circuits and early machine control and I/O boards."));
        ItemList.TechResearchData2 .set(addItem(2 , "Research Data - Projection", "Optical layouts for projecting machine structures into the world with a Holo-Projector."));
        ItemList.TechResearchData3 .set(addItem(3 , "Research Data - Silicon Theory", "Measurements of silicon's electrical and crystalline properties for chip fabrication."));
        ItemList.TechResearchData4 .set(addItem(4 , "Research Data - Crystallizer", "Crystal growth and nucleation data used to design the first Crystallizer."));
        ItemList.TechResearchData5 .set(addItem(5 , "Research Data - Basic Circuit Design", "Circuit layouts for basic processors and automated control."));
        ItemList.TechResearchData6 .set(addItem(6 , "Research Data - Arc Processing", "Operating ranges for electric arcs used to process materials without damaging them."));
        ItemList.TechResearchData7 .set(addItem(7 , "Research Data - Pressure Vessels", "Pressure tests and seal designs used to develop the Autoclave."));
        ItemList.TechResearchData8 .set(addItem(8 , "Research Data - Electromagnetic Induction", "Coil and magnetic field measurements for electric dynamos and electromagnets."));
        ItemList.TechResearchData9 .set(addItem(9 , "Research Data - Battery Principles", "Electrochemical data for storing power in lead-acid batteries."));
        ItemList.TechResearchData10.set(addItem(10, "Research Data - Thermoelectric Cooling", "Measurements of heat transfer through a powered semiconductor for thermoelectric coolers."));
        ItemList.TechResearchData11.set(addItem(11, "Research Data - Laser Fundamentals", "Optical cavity and gas excitation data for an early gas laser emitter."));
        ItemList.TechResearchData12.set(addItem(12, "Research Data - Precision Laser Control", "Beam alignment and pulse control data for laser engraving and circuit assembly."));
        ItemList.TechResearchData13.set(addItem(13, "Research Data - Single-Crystal Silicon", "Growth conditions for drawing uniform silicon boules in a Crystallisation Crucible."));
        ItemList.TechResearchData14.set(addItem(14, "Research Data - Low-Tier Circuit Design", "Layout for the improved circuit core made from higher-quality silicon wafers."));
        ItemList.TechResearchData15.set(addItem(15, "Research Data - Certus Applications", "Records how Certus compresses matter and how to use it in processors."));
        ItemList.TechResearchData16.set(addItem(16, "Research Data - Intelligent Certus", "Records how intelligent gold directs Certus flow, forming the basis of the Intelligent Core."));
        ItemList.TechResearchData17.set(addItem(17, "Research Data - High-Voltage Generation", "Control data for keeping higher-voltage dynamos stable under load."));
        ItemList.TechResearchData18.set(addItem(18, "Research Data - Photolithography", "Mask alignment, exposure and wafer processing data for finer circuit features."));
        ItemList.TechResearchData19.set(addItem(19, "Research Data - Computer Systems", "Interface standards linking processors, memory and peripherals in the first computer systems."));
        ItemList.TechResearchData20.set(addItem(20, "Research Data - CNC Lathes", "Positioning and motor control data for machining parts on a CNC Lathe."));
        ItemList.TechResearchData21.set(addItem(21, "Research Data - Space Fundamentals", "Vacuum and pressure data for developing sealed spacesuit fabrics and sealants."));
        ItemList.TechResearchData22.set(addItem(22, "Research Data - Rocket Fundamentals", "Airframe and thrust calculations used to build and assemble rockets."));
        ItemList.TechResearchData23.set(addItem(23, "Research Data - Introduction to Spaceflight", "Navigation and life support notes for the Rocket Guidance Computer and crewed flight."));
        ItemList.TechResearchData24.set(addItem(24, "Research Data - Protective Gas Applications", "Atmosphere control data for high-purity processing, with gas recipes for laser emitters."));
        ItemList.TechResearchData25.set(addItem(25, "Research Data - Entry-Level Computers", "Improved circuit layouts behind the TF3586 family of computers."));
        ItemList.TechResearchData26.set(addItem(26, "Research Data - Blade Aerodynamics", "Flow profiles and load measurements for turbomachinery blades."));
        ItemList.TechResearchData27.set(addItem(27, "Research Data - Atomic Structure", "Reaction measurements used to infer how atoms and molecules are arranged."));
        ItemList.TechResearchData28.set(addItem(28, "Research Data - Nuclear Theory", "A model of nuclear states and the conditions under which nuclei can change."));
        ItemList.TechResearchData29.set(addItem(29, "Research Data - Computer T3", "Instruction flow and cache designs used in 10-series computers and early compute nodes."));
        ItemList.TechResearchData30.set(addItem(30, "Research Data - Fission Control Theory", "Monitoring and control data for keeping a fission reactor within its operating limits."));
        ItemList.TechResearchData31.set(addItem(31, "Research Data - Radiographic Imaging", "Records how penetrating radiation reveals internal defects in materials."));
        ItemList.TechResearchData32.set(addItem(32, "Research Data - Electron Microscopy", "Electron beam focusing and imaging data for resolving fine structures."));
        ItemList.TechResearchData33.set(addItem(33, "Research Data - Computer T4", "Wafer inspection data that improves the yields of 20- and 36-series processors."));
        ItemList.TechResearchData34.set(addItem(34, "Research Data - Catalyst Principles", "Reaction pathway and activation energy data for designing catalysts."));
        ItemList.TechResearchData35.set(addItem(35, "Research Data - Advanced Plastics", "Polymer chain designs for making PEEK, a heat-resistant structural and insulating material."));
        ItemList.TechResearchData36.set(addItem(36, "Research Data - Computer T5", "Fin-shaped transistor designs that limit leakage in 36v2 computers."));
        ItemList.TechResearchData37.set(addItem(37, "Research Data - Space Station Theory", "Orbital layout and assembly plans for constructing a stable space station."));
        ItemList.TechResearchData38.set(addItem(38, "Research Data - Microgravity Applications", "Spaceborne crystal growth data on how reduced convection and settling affect materials."));
        ItemList.TechResearchData39.set(addItem(39, "Research Data - Cosmic Radiation Research", "An analysis of cosmic radiation background, energy spectra and high-energy particle events."));
        ItemList.TechResearchData40.set(addItem(40, "Research Data - Computer T6", "Orbital crystal growth results used to make higher-quality wafers for 36v3 computers."));
        ItemList.TechResearchData41.set(addItem(41, "Research Data - Naquadah Properties", "Measurements of Naquadah's crystal lattice, neutron capture and unusual nuclear states."));
        ItemList.TechResearchData42.set(addItem(42, "Research Data - Mirror Silver Applications", "Shows how Mirror Silver preserves quantum correlations at engineering scales."));
        ItemList.TechResearchData43.set(addItem(43, "Research Data - Computer T7", "Designs for 36v4 computers, dedicated accelerators and high-speed interconnects."));
        ItemList.TechResearchData44.set(addItem(44, "Research Data - Compute Clusters", "Plans for combining compute, storage, networking, cooling and power into a scalable cluster."));
        ItemList.TechResearchData45.set(addItem(45, "Research Data - Experimental Tokamak", "Magnetic confinement and short-pulse ignition data for the experimental tokamak."));
        ItemList.TechResearchData46.set(addItem(46, "Research Data - Computational Modelling", "Records validated models for simulating materials, fluids and nuclear reactions on a cluster."));
        ItemList.TechResearchData47.set(addItem(47, "Research Data - Commercial Tokamak", "Long-pulse confinement and cooling data for a tokamak capable of sustained power output."));
        ItemList.TechResearchData48.set(addItem(48, "Research Data - Experimental Laser Fusion", "Pulse timing and diagnostic layouts for compressing targets in an experimental laser chamber."));
        ItemList.TechResearchData49.set(addItem(49, "Research Data - Artificial Intelligence Research", "Training and calibration results for AI equipment that automates research tasks."));
        ItemList.TechResearchData50.set(addItem(50, "Research Data - Quantum Element Fabrication", "Models for arranging nucleons and electrons to synthesize elements and isotopes."));
        ItemList.TechResearchData51.set(addItem(51, "Research Data - Mirror Silver Quantization", "Control parameters for converting Mirror Silver into Quantum Gold in the quantization furnace."));
        ItemList.TechResearchData52.set(addItem(52, "Research Data - Quantum Gold Applications", "Designs for using Quantum Gold in field control, signal amplification and observation equipment."));
        ItemList.TechResearchData53.set(addItem(53, "Research Data - Quantum Observation", "A study of measurement, entanglement and decoherence, submitted for Quantum Compute T1."));
        ItemList.TechResearchData54.set(addItem(54, "Research Data - Quantum Communication", "Entanglement channel designs for the Quantum Communication Relay."));
        ItemList.TechResearchData55.set(addItem(55, "Research Data - Quantum Compute T1", "Control, cooling and error correction data for the first quantum computing array."));
        ItemList.TechResearchData56.set(addItem(56, "Research Data - Transition Theory", "Models transitions between energy and matter states as a basis for spatial jumps."));
        ItemList.TechResearchData57.set(addItem(57, "Research Data - Quantum Organic Production", "Molecular assembly models for building custom polymers in the quantum production unit."));
        ItemList.TechResearchData58.set(addItem(58, "Research Data - Quantum Structure Theory", "Identifies six repeatable quark responses and records the coupling model used by the Quark Coupler."));
        ItemList.TechResearchData59.set(addItem(59, "研究数据-刻金性质", "刻金结构自保持、可寻址改写与局域隔离的研究成果；由研究完成后的打印机生成。"));
        ItemList.TechResearchData60.set(addItem(60, "Research Data - Miniature Quantum Computing", "Integration data for packaging quantum processors and controllers into compact modules."));
        ItemList.TechResearchData61.set(addItem(61, "研究数据-强力物质生产", "录入研究数据库，授权装配强力物质合成炉、核尺度稳定器、约束环及亚量子束流接口。"));
        ItemList.TechResearchData62.set(addItem(62, "研究数据-强力物质理论", "核束缚响应与核尺度约束模型的研究成果，供后续强力物质生产工程使用。"));
        ItemList.TechResearchData63.set(addItem(63, "Research Data - Zero-Point Field Theory", "Models vacuum fluctuations and field polarization for later zero-point engineering."));
        ItemList.TechResearchData64.set(addItem(64, "Research Data - Zero-Point Energy Generation", "Field stabilization and control models for extracting energy from the vacuum."));
        ItemList.TechResearchData65.set(addItem(65, "Research Data - Zero-Point Matter Generation", "A model for converting field energy into atoms, isotopes and more complex materials."));
        ItemList.TechResearchData66.set(addItem(66, "Research Data - Unified Theory of Science and Magic", "A unified model for describing and modifying the rules that govern material behaviour."));
        ItemList.TechResearchData67.set(addItem(67, "Research Data - Infinity", "A model of matter that maintains its structure while expanding the range of states it can take."));
        ItemList.TechResearchData68.set(addItem(68, "Research Data - Spacetime Computing", "Designs for computing arrays that solve field evolution, scale changes and causal constraints."));
        ItemList.TechResearchData69.set(addItem(69, "Research Data - Commercial Laser Fusion", "Pulse and target diagnostics used to scale laser fusion up to industrial isotope production."));
        ItemList.TechResearchData70.set(addItem(70, "Research Data - Inductive Wireless Power", "Industrial induction designs for short-range EU transfer, with losses over distance."));
        ItemList.TechResearchData71.set(addItem(71, "Research Data - Quantum Wireless Power", "Channel designs for cross-dimensional power transfer that preserves the original energy type."));
        ItemList.TechResearchData72.set(addItem(72, "Quantum Compute T2 Research Data", "Fault-tolerant quantum computing data covering encoding, error correction and readout."));
        ItemList.TechResearchData73.set(addItem(73, "Subatomic Observation Research Data", "Observation standards for the Subquantum Interferometer and Structure Analysis Station."));

        ItemList.TechResearchData74.set(addItem(74, "Research Print: Probe Equipment", "Authorizes probe hardware, propellant, and equipment for preparing and launching the probe."));
        ItemList.TechResearchData75.set(addItem(75, "Research Print: Near-Star Navigation and Telemetry", "Records the verified near-star flight path and authorizes the guidance module."));
        ItemList.TechResearchData76.set(addItem(76, "Research Print: Dyson Cloud Collection", "Authorizes independent solar sails and the receiver that collects their light."));
        ItemList.TechResearchData77.set(addItem(77, "Research Print: Dyson Sphere Structural Engineering", "Authorizes construction and landing for the first Dyson collector node."));
        ItemList.TechResearchData78.set(addItem(78, "Research Print: Dyson Engineering Operations", "Authorizes engineering, relay and radiator nodes, plus local power conversion."));
        ItemList.TechResearchData79.set(addItem(79, "Research Print: Near-Star Residence and Research", "Authorizes life-support and research nodes for near-star residence and field experiments."));
        ItemList.TechResearchData80.set(addItem(80, "Near-Star Materials and Heat-Flow Validation Report", "Validates materials and stellar heat flow at commissioned research nodes."));
        ItemList.TechResearchData81.set(addItem(81, "Research Data - Extra-High-Voltage Generation", "Authorizes the single-block IV dynamo in the research assembler."));
        ItemList.DysonResidenceRecord.set(addItem(1028, "Dyson Maintenance Platform Residence Record", "Records suited work, cabin pressure and conversion heat flow. Submit for Near-Star Residence and Research."));
        ItemList.DysonTelemetry.set(addItem(1025, "Near-Star Probe Telemetry", "A completed probe flight record. Submit for Near-Star Navigation and Telemetry to establish the target star."));
        ItemList.DysonCloudSurvey.set(addItem(1026, "Dyson Cloud Field Measurements", "Measured light, power output and sail losses. Submit for Dyson Sphere Structural Engineering."));

        ItemList.DysonNodeAcceptance.set(addItem(1027, "Dyson Node Acceptance Record", "The collector node's acceptance record. Submit for Dyson Engineering Operations."));

        ItemList.CosmicRadiationBackgroundData .set(addItem(1000, "Cosmic Radiation Background Data", "A baseline radiation measurement. Submit for Cosmic Radiation Research."));
        ItemList.CosmicRadiationSpectrumData   .set(addItem(1001, "Cosmic Radiation Spectrum Data", "A radiation energy spectrum used in Cosmic Radiation Research and Dyson Cloud Collection."));
        ItemList.HighEnergyCosmicParticleData  .set(addItem(1002, "High-Energy Cosmic Particle Data", "A record of high-energy particle events. Submit for Cosmic Radiation Research."));
        ItemList.TokamakPlasmaData             .set(addItem(1003, "Tokamak Plasma Data", "A magnetic confinement measurement from an experimental tokamak for Commercial Tokamak research."));
        ItemList.TokamakNeutronData            .set(addItem(1004, "Tokamak Neutron Data", "A neutron flux measurement from an experimental tokamak for Commercial Tokamak research."));
        ItemList.LaserFusionCompressionData    .set(addItem(1005, "Laser Fusion Compression Data", "A target compression trace for Commercial Laser Fusion research."));
        ItemList.LaserFusionNeutronData        .set(addItem(1006, "Laser Fusion Neutron Data", "A neutron yield measurement for Commercial Laser Fusion research."));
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

        ItemList.NuclearBindingResponseData    .set(addItem(1023, "核束缚响应记录", "以刻金为结构基准，记录分析纯铀-238 样品的中子辐照响应；提交研究物品台用于强力物质理论。"));
        ItemList.NuclearScaleConfinementData   .set(addItem(1024, "核尺度约束记录", "记录刻金基准上的核尺度约束响应；结合时空计算建立强力物质的约束模型。"));

        ItemList.VacuumFieldData.set(addItem(1030, "Zero-Point Field Parameters", "Consumed by vacuum capture. Reusable reference for extraction, matter generation and lattice writing."));
        ItemList.VacuumSample.set(addItem(1031, "Vacuum Sample", "A trapped fluctuation, spent on extraction or synthesis."));
        ItemList.ExtractionRecord.set(addItem(1032, "Stable Extraction Record", "Issued after delivering a full batch to a load. Submit for Zero-Point Matter Generation."));
        ItemList.ZeroPointMatter.set(addItem(1033, "Zero-Point Matter", "Select a nuclide with a dust template, or encode a complex structure in the Structure Writer."));
        ItemList.ZeroPointLattice.set(addItem(1034, "Zero-Point Lattice", "An addressable lattice written from carbon, silicon and zero-point matter. Carries compiled rules."));
        ItemList.ExchangeModule.set(addItem(1035, "Exchange Module", "Permits platinum, iridium and osmium substitution. Consumed when making Infinity Ingots."));
        ItemList.PackingModule.set(addItem(1036, "Packing Module", "Replaces field parameters for higher lattice yield. Also used in self-sustaining stabilizers."));

        ItemList.BlankResurrectionPlate.set(addItem(BLANK_PLATE, "Blank Resurrection Plate", "Carry in your inventory when summoning an Ancient Ender Dragon. One plate records a successful ritual."));
        ItemList.ResurrectionImprint.set(addItem(IMPRINT, "Resurrection Imprint", "Reusable reference. Compare with a confinement record and awakened ingot in the Subquantum Interferometer."));
        ItemList.DragonConfinementData.set(addItem(1042, "Draconic Confinement Response", "The heart and ingot survive the measurement. Submit one for Strong Matter Production; keep one as a template."));
        ItemList.DragonCoherenceData.set(addItem(1043, "Draconic Self-Consistency Record", "Submit one for Zero-Point Matter Generation. Reusable template for awakening, draconium, structure writing and chaos measurements."));
        ItemList.ChaosPerturbationData.set(addItem(1044, "Chaos Rule Perturbation Record", "The shard survives the measurement. Submit one for Unification; keep a template for Reality Field Generators."));

        ItemList.TechResearchData  .set(addItem(32766, "Common Research Data", "Generic research data carrier used by the research printer."));
    }

    @Override
    public int getDefaultStackLimit(ItemStack stack) {
        int meta = stack.getItemDamage();
        return meta == BLANK_PLATE || meta == IMPRINT ? 1 : super.getDefaultStackLimit(stack);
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
            int width = tag.getInteger("dysonNodeWidth");
            if (width <= 0) width = 16; // Receipts issued before size selection.
            lines.add(String.format(LH.get("ktfru.dyson.acceptance.tooltip"), node % width, node / width));
        } else if ((stack.getItemDamage() == 1024 || stack.getItemDamage() == 1026) && tag.hasKey("dysonSurvey", 10)) {
            NBTTagCompound survey = tag.getCompoundTag("dysonSurvey");
            lines.add(String.format(LH.get("ktfru.dyson.survey.power"), survey.getDouble("light"), survey.getLong("eu")));
            lines.add(String.format(LH.get("ktfru.dyson.survey.sails"), survey.getDouble("active"), survey.getDouble("lost")));
        }
    }
}
