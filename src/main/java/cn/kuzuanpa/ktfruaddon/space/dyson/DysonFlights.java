package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonLaunchStation;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;

import java.util.*;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

public final class DysonFlights {
    public static final int PREPARATION = 200, CRATES = 4, SAILS_PER_CRATE = 32;
    public static final int MAX_ORDERS = 64, EU_PER_TICK = 512;
    private static final int SURVEY_INTERVAL = 1200;
    public static final int PROBE = 0, SAIL = 1, FUEL = 2, TELEMETRY = 3, SURVEY = 4, STRUCTURE = 5, PREFAB = 6, ACCEPTANCE = 7, MAINTENANCE = 8, RESIDENCE = 9;
    public enum State {PREPARING, IN_FLIGHT, RETURNING, DELIVERED, CANCELLED, RETURNED}

    static final int PARTS_PER_CRATE = 32;
    long structureParts, prefabs, maintenancePacks;

    public static String cargoLabel(int cargo) {
        switch (cargo) {
            case PROBE: return "launch.probe";
            case STRUCTURE: return "launch.structure";
            case PREFAB: return "launch.prefab";
            case MAINTENANCE: return "launch.maintenance";
            default: return "launch.sail";
        }
    }

    public static boolean constructionCargo(int cargo) {return cargo == STRUCTURE || cargo == PREFAB || cargo == MAINTENANCE;}

    final DysonOrbit orbit = new DysonOrbit();
    final Map<UUID, Handoff> handoffs = new HashMap<>();
    private final NavigableMap<Long, Flight> history = new TreeMap<>();
    private final Map<UUID, Flight> latest = new HashMap<>();
    private final Map<UUID, Flight> preparing = new HashMap<>();
    private final PriorityQueue<Flight> arrivals = new PriorityQueue<>(Comparator
            .comparingLong((Flight f) -> f.due).thenComparingLong(f -> f.id));
    private final LinkedHashMap<Long, Flight> returns = new LinkedHashMap<>();
    private final NavigableMap<Long, Flight> telemetry = new TreeMap<>();
    private final Map<UUID, NBTTagCompound> surveys = new HashMap<>();
    private final Set<UUID> collectingSurveys = new HashSet<>();
    private final Set<Long> collecting = new HashSet<>();
    private long nextId = 1;

    public Flight preparing(UUID station) {return preparing.get(station);}
    public Flight latest(UUID station) {return latest.get(station);}
    public Flight get(long id) {return history.get(id);}
    boolean full() {return preparing.size() + arrivals.size() + handoffs.size() >= MAX_ORDERS;}
    boolean pendingOrder(UUID station) {return preparing.containsKey(station);}
    public boolean hasTransit(UUID station) {
        for (Flight flight : arrivals) if (station.equals(flight.station)) return true;
        return false;
    }

    public NBTTagList activeForStation(UUID station) {
        NBTTagList tags = new NBTTagList();
        Flight pending = preparing.get(station);
        if (pending != null) tags.appendTag(pending.summary());
        arrivals.stream().filter(flight -> station.equals(flight.station) && flight.state == State.IN_FLIGHT)
                .sorted(Comparator.comparingLong(flight -> flight.id)).forEach(flight -> tags.appendTag(flight.summary()));
        return tags;
    }

    public int inTransit() {return arrivals.size();}
    public int pending() {return preparing.size();}
    public long deployedSails() {return orbit.deployed();}

    /** Cargo is addressed to the star, not to any single node. Only send this list on review. */
    NBTTagList activeOrders() {
        NBTTagList orders = new NBTTagList();
        List<Flight> active = new ArrayList<>(preparing.values());
        active.addAll(arrivals);
        active.sort(Comparator.comparingLong(flight -> flight.id));
        for (Flight flight : active) orders.appendTag(flight.summary());
        return orders;
    }

    // Acceptance and residence records share one transfer slot per cell. -1 is reserved for surveys.
    static long nodeReceiptId(int index) {return -2L - index;}
    boolean hasNodeHandoff(int index) {return collecting.contains(nodeReceiptId(index));}

    Flight reserve(Handoff batch, long now) {
        Flight flight = new Flight(nextId++, batch.station, batch.operator, batch.research, batch.cargo, batch.count,
                batch.fuel, batch.dimension, batch.x, batch.y, batch.z, batch.travel);
        flight.sector = batch.sector;
        add(flight);
        if (flight.cargo == SAIL) orbit.startCampaign(now);
        return flight;
    }

    private void add(Flight flight) {
        history.put(flight.id, flight);
        latest.put(flight.station, flight);
        switch (flight.state) {
            case PREPARING: preparing.put(flight.station, flight); break;
            case IN_FLIGHT:
            case RETURNING: arrivals.add(flight); break;
            default: indexOutput(flight);
        }
    }

    private void indexOutput(Flight flight) {
        if (flight.cargo == PROBE && flight.state == State.DELIVERED && flight.telemetryBatch == null) {
            telemetry.put(flight.id, flight);
        }
        if (flight.returnCargo > 0 || flight.returnFuel > 0) returns.put(flight.id, flight);
    }

    void cancelMissingStations(int star, DysonProjects projects) {
        for (Flight flight : new ArrayList<>(preparing.values())) {
            WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(flight.dimension);
            if (world == null || !world.getChunkProvider().chunkExists(flight.x >> 4, flight.z >> 4)) continue;
            TileEntity tile = world.getTileEntity(flight.x, flight.y, flight.z);
            if (!(tile instanceof DysonLaunchStation) || !((DysonLaunchStation) tile).matchesStation(flight.station)) {
                projects.removeStation(star, flight.station);
            }
        }
    }

    boolean launch(UUID station, long id, long now) {
        Flight flight = preparing.get(station);
        if (flight == null || flight.id != id) return false;
        preparing.remove(station);
        flight.state = State.IN_FLIGHT;
        flight.launched = now;
        flight.due = now + flight.travel;
        arrivals.add(flight);
        if (flight.cargo == SAIL) orbit.launch(flight.count * SAILS_PER_CRATE, now);
        return true;
    }

    boolean cancel(Flight flight, long now) {
        if (flight.state == State.PREPARING) {
            preparing.remove(flight.station);
            flight.returnCargo = flight.count;
            flight.returnFuel = flight.fuel;
            flight.state = State.CANCELLED;
            indexOutput(flight);
            return true;
        }
        if (flight.state != State.IN_FLIGHT) return false;
        arrivals.remove(flight);
        flight.state = State.RETURNING;
        flight.due = now + Math.max(20, now - flight.launched);
        if (flight.cargo == SAIL) orbit.recordLoss(flight.count * SAILS_PER_CRATE);
        arrivals.add(flight);
        return true;
    }

    Flight settle(long id, long now, long sailTime, boolean targetValid) {
        Flight flight = get(id);
        if (flight == null || (flight.state != State.IN_FLIGHT && flight.state != State.RETURNING) || flight.due > now) return flight;
        arrivals.remove(flight);
        if (flight.state == State.RETURNING || !targetValid) {
            if (flight.state != State.RETURNING && flight.cargo == SAIL) {
                orbit.recordLoss(flight.count * SAILS_PER_CRATE);
            }
            flight.state = State.RETURNED;
            flight.returnCargo = flight.count;
        } else {
            flight.state = State.DELIVERED;
            if (flight.cargo == STRUCTURE) structureParts += flight.count * PARTS_PER_CRATE;
            if (flight.cargo == PREFAB) prefabs += flight.count;
            if (flight.cargo == MAINTENANCE) maintenancePacks += flight.count;
            if (flight.cargo == SAIL) {
                int sails = flight.count * SAILS_PER_CRATE;
                orbit.resolve(sails, sails, sailTime, sailTime, flight.sector);
            }
        }
        indexOutput(flight);
        return flight;
    }

    int tick(long now, long sailTime, boolean targetValid, int budget) {
        while (budget > 0 && !arrivals.isEmpty() && arrivals.peek().due <= now) {
            Flight flight = arrivals.peek();
            settle(flight.id, now, sailTime, targetValid);
            --budget;
        }
        return budget;
    }

    private Flight nextOutput() {
        for (Flight flight : telemetry.values()) if (!collecting.contains(flight.id)) return flight;
        for (Flight flight : returns.values()) if (!collecting.contains(flight.id)) return flight;
        return null;
    }

    void startHandoff(Handoff batch) {
        handoffs.put(batch.station, batch);
        if (batch.cargo == SURVEY) collectingSurveys.add(batch.research);
        else if (batch.output()) collecting.add(batch.flightId);
    }

    void clearHandoff(Handoff batch) {
        handoffs.remove(batch.station);
        if (batch.cargo == SURVEY) collectingSurveys.remove(batch.research);
        else if (batch.output()) collecting.remove(batch.flightId);
    }

    void collect(Handoff batch) {
        if (batch.cargo == SURVEY) {
            writeUuid(surveys.get(batch.research), "issued", batch.id);
            return;
        }
        Flight flight = history.get(batch.flightId);
        if (batch.cargo == TELEMETRY) {
            flight.telemetryBatch = batch.id;
            telemetry.remove(flight.id);
        } else if (batch.cargo == FUEL) {
            flight.returnFuel = 0;
        } else {
            flight.returnCargo = 0;
        }
        if (flight.returnCargo == 0 && flight.returnFuel == 0) returns.remove(flight.id);
    }

    boolean recordSurvey(UUID research, long now, long sailTime, double absorbed, double light, long eu) {
        NBTTagCompound previous = surveys.get(research);
        UUID issued = previous == null ? null : readUuid(previous, "issued");
        if (previous != null && (issued == null || now - previous.getLong("tick") < SURVEY_INTERVAL)) return false;
        if (eu <= 0 || light <= 0 || orbit.active(sailTime) + absorbed < 1) return false;
        NBTTagCompound survey = new NBTTagCompound();
        orbit.summarize(survey, now, sailTime, absorbed);
        if (survey.getDouble("lost") <= 0) return false;
        survey.setLong("tick", now);
        survey.setDouble("light", light);
        survey.setLong("eu", eu);
        if (issued != null) {
            NBTTagList earlier = previous.getTagList("earlier", NBT.TAG_COMPOUND);
            NBTTagCompound sample = new NBTTagCompound();
            writeUuid(sample, "issued", issued);
            earlier.appendTag(sample);
            survey.setTag("earlier", earlier);
        }
        surveys.put(research, survey);
        return true;
    }

    public NBTTagCompound survey(UUID research) {
        NBTTagCompound survey = surveys.get(research);
        NBTTagCompound viewing = survey == null ? new NBTTagCompound() : (NBTTagCompound) survey.copy();
        viewing.removeTag("earlier");
        viewing.removeTag("researchMost");
        viewing.removeTag("researchLeast");
        return viewing;
    }

    boolean hasSurvey(UUID batch) {
        return batch != null && surveys.values().stream().anyMatch(survey -> matchesSurvey(survey, batch));
    }

    private static boolean matchesSurvey(NBTTagCompound survey, UUID batch) {
        if (batch.equals(readUuid(survey, "issued"))) return true;
        NBTTagList earlier = survey.getTagList("earlier", NBT.TAG_COMPOUND);
        for (int i = 0; i < earlier.tagCount(); i++) if (batch.equals(readUuid(earlier.getCompoundTagAt(i), "issued"))) return true;
        return false;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("next", nextId);
        tag.setLong("structureParts", structureParts);
        tag.setLong("prefabs", prefabs);
        tag.setLong("maintenancePacks", maintenancePacks);
        tag.setTag("orbit", orbit.save());
        NBTTagList orders = new NBTTagList(), transfers = new NBTTagList(), samples = new NBTTagList();
        for (Flight flight : history.values()) orders.appendTag(flight.save());
        for (Handoff handoff : handoffs.values()) transfers.appendTag(handoff.save());
        tag.setTag("orders", orders);
        tag.setTag("handoffs", transfers);
        surveys.forEach((research, survey) -> {
            NBTTagCompound sample = (NBTTagCompound) survey.copy();
            writeUuid(sample, "research", research);
            samples.appendTag(sample);
        });
        tag.setTag("surveys", samples);
        return tag;
    }

    void load(NBTTagCompound tag) {
        orbit.load(tag.getCompoundTag("orbit"));
        structureParts = Math.max(0, tag.getLong("structureParts"));
        prefabs = Math.max(0, tag.getLong("prefabs"));
        maintenancePacks = Math.max(0, tag.getLong("maintenancePacks"));
        nextId = Math.max(1, tag.getLong("next"));
        NBTTagList orders = tag.getTagList("orders", NBT.TAG_COMPOUND);
        for (int i = 0; i < orders.tagCount(); i++) add(new Flight(orders.getCompoundTagAt(i)));
        NBTTagList samples = tag.getTagList("surveys", NBT.TAG_COMPOUND);
        for (int i = 0; i < samples.tagCount(); i++) {
            NBTTagCompound survey = samples.getCompoundTagAt(i);
            UUID research = readUuid(survey, "research");
            if (research != null) surveys.put(research, survey);
        }
        NBTTagList transfers = tag.getTagList("handoffs", NBT.TAG_COMPOUND);
        for (int i = 0; i < transfers.tagCount(); i++) startHandoff(new Handoff(transfers.getCompoundTagAt(i)));
    }

    public static final class Flight {
        public final long id;
        public final UUID station, operator, research;
        public final int cargo, count, fuel, dimension, x, y, z, travel;
        public int sector = DysonOrbit.DEFAULT_SECTOR;
        private long launched, due;
        private State state = State.PREPARING;
        private int returnCargo, returnFuel;
        private UUID telemetryBatch;

        Flight(long id, UUID station, UUID operator, UUID research, int cargo, int count, int fuel,
               int dimension, int x, int y, int z, int travel) {
            this.id = id;
            this.station = station;
            this.operator = operator;
            this.research = research;
            this.cargo = cargo;
            this.count = count;
            this.fuel = fuel;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.travel = travel;
        }

        Flight(NBTTagCompound tag) {
            this(tag.getLong("id"), readUuid(tag, "station"), readUuid(tag, "operator"), readUuid(tag, "research"),
                    tag.getInteger("cargo"), tag.getInteger("count"), tag.getInteger("fuel"),
                    tag.getInteger("dimension"), tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"), tag.getInteger("travel"));
            sector = tag.hasKey("sector") ? tag.getInteger("sector") : -1;
            if (sector < -1 || sector >= DysonOrbit.SECTORS) sector = DysonOrbit.DEFAULT_SECTOR;
            state = State.values()[tag.getByte("state")];
            launched = tag.getLong("launch");
            due = tag.getLong("due");
            returnCargo = tag.getInteger("returnCargo");
            returnFuel = tag.getInteger("returnFuel");
            telemetryBatch = readUuid(tag, "telemetryBatch");
        }

        public State state() {return state;}
        public boolean matchesTelemetry(UUID batch) {return batch != null && batch.equals(telemetryBatch);}

        public NBTTagCompound summary() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong("id", id);
            tag.setByte("state", (byte) state.ordinal());
            tag.setInteger("cargo", cargo);
            tag.setInteger("count", count);
            tag.setInteger("sector", sector);
            tag.setLong("due", due);
            return tag;
        }

        NBTTagCompound save() {
            NBTTagCompound tag = summary();
            writeUuid(tag, "station", station);
            writeUuid(tag, "operator", operator);
            writeUuid(tag, "research", research);
            tag.setInteger("fuel", fuel);
            tag.setInteger("dimension", dimension);
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
            tag.setInteger("travel", travel);
            tag.setInteger("sector", sector);
            tag.setLong("launch", launched);
            tag.setInteger("returnCargo", returnCargo);
            tag.setInteger("returnFuel", returnFuel);
            if (telemetryBatch != null) writeUuid(tag, "telemetryBatch", telemetryBatch);
            return tag;
        }
    }

    /** Intent persisted before changing staging slots, paired with the chunk-side batch ID. */
    public static final class Handoff {
        public final UUID id, station, operator, research;
        public final long flightId;
        public final int cargo, count, fuel, dimension, x, y, z, travel;

        Handoff(UUID id, UUID station, UUID operator, UUID research, long flightId, int cargo, int count,
                int fuel, int dimension, int x, int y, int z, int travel) {
            this.id = id;
            this.station = station;
            this.operator = operator;
            this.research = research;
            this.flightId = flightId;
            this.cargo = cargo;
            this.count = count;
            this.fuel = fuel;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.travel = travel;
        }

        Handoff(NBTTagCompound tag) {
            this(readUuid(tag, "batch"), readUuid(tag, "station"), readUuid(tag, "operator"), readUuid(tag, "research"),
                    tag.getLong("flight"), tag.getInteger("cargo"), tag.getInteger("count"), tag.getInteger("fuel"),
                    tag.getInteger("dimension"), tag.getInteger("x"), tag.getInteger("y"),
                    tag.getInteger("z"), tag.getInteger("travel"));
            sector = tag.hasKey("sector") ? tag.getInteger("sector") : -1;
            if (sector < -1 || sector >= DysonOrbit.SECTORS) sector = DysonOrbit.DEFAULT_SECTOR;
        }

        public int sector = DysonOrbit.DEFAULT_SECTOR;

        public boolean output() {return flightId != 0;}
        int acceptanceNode() {return (int) (-2 - flightId);}

        NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            writeUuid(tag, "batch", id);
            writeUuid(tag, "station", station);
            writeUuid(tag, "operator", operator);
            writeUuid(tag, "research", research);
            tag.setInteger("sector", sector);
            tag.setLong("flight", flightId);
            tag.setInteger("cargo", cargo);
            tag.setInteger("count", count);
            tag.setInteger("fuel", fuel);
            tag.setInteger("dimension", dimension);
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
            tag.setInteger("travel", travel);
            return tag;
        }
    }

    Handoff output(UUID station, UUID operator, int dimension, int x, int y, int z) {
        Flight flight = nextOutput();
        if (flight == null) {
            for (Map.Entry<UUID, NBTTagCompound> entry : surveys.entrySet()) {
                UUID sampleOwner = entry.getKey();
                if (readUuid(entry.getValue(), "issued") == null && !collectingSurveys.contains(sampleOwner)) {
                    return new Handoff(UUID.randomUUID(), station, operator, sampleOwner, -1, SURVEY, 1, 0, dimension, x, y, z, 0);
                }
            }
            return null;
        }
        boolean sample = flight.cargo == PROBE && flight.state == State.DELIVERED;
        int cargo = sample ? TELEMETRY : flight.returnCargo > 0 ? flight.cargo : FUEL;
        int count = sample ? 1 : cargo == FUEL ? flight.returnFuel : flight.returnCargo;
        return new Handoff(UUID.randomUUID(), station, operator, flight.research, flight.id, cargo, count, 0, dimension, x, y, z, 0);
    }
}
