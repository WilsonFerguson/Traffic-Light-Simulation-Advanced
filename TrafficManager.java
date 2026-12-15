import library.core.*;
import GameEngine.*;
import java.util.*;

public class TrafficManager extends PComponent {
    Builder builder;

    ArrayList<Segment> segments;
    HashMap<TrafficType, ArrayList<Segment>> segmentsOpening;
    ArrayList<Segment> segmentsOpeningAll;
    ArrayList<Segment> segmentsClosing;

    ArrayList<RoadUser> traffic;

    boolean autoSpawnTraffic = true;

    public TrafficManager(Builder builder) {
        this.builder = builder;

        this.segments = null;
        segmentsOpening = new HashMap<TrafficType, ArrayList<Segment>>();
        segmentsOpeningAll = new ArrayList<Segment>();
        this.segmentsClosing = null;

        traffic = new ArrayList<RoadUser>();
    }

    public void setSegments(ArrayList<Segment> segments, ArrayList<Segment> segmentsOpening,
            ArrayList<Segment> segmentsClosing) {
        this.segments = segments;

        this.segmentsOpening = new HashMap<TrafficType, ArrayList<Segment>>();
        this.segmentsOpeningAll = new ArrayList<Segment>();
        for (Segment segment : segmentsOpening) {
            addOpeningSegment(segment);
        }

        this.segmentsClosing = segmentsClosing;
        for (Segment segment : segmentsClosing) {
            if (segment.trafficType == TrafficType.BIKE_2WAY || segment.trafficType == TrafficType.PEDESTRIAN) {
                addOpeningSegment(segment);
            }
        }
    }

    public void addOpeningSegment(Segment segment) {
        if (!segmentsOpening.containsKey(segment.trafficType))
            segmentsOpening.put(segment.trafficType, new ArrayList<Segment>());
        segmentsOpening.get(segment.trafficType).add(segment);

        segmentsOpeningAll.add(segment);
    }

    public RoadUser spawnTraffic() {
        ArrayList<Segment> segmentsOV = new ArrayList<>();
        ArrayList<Segment> segmentsVulnerable = new ArrayList<>();
        ArrayList<Segment> segmentsCar = new ArrayList<>();

        int earliestIndexAllowed = 2;
        for (Segment segment : segmentsOpeningAll) {
            if (segment.trafficType == TrafficType.MEDIAN)
                continue;

            boolean invalid = false;
            for (RoadUser roadUser : traffic) {
                if (roadUser.currentSegment != segment)
                    continue;

                if (roadUser.targetSegmentIndex <= earliestIndexAllowed) {
                    invalid = true;
                    break;
                }
            }
            if (!invalid) {
                switch (segment.trafficType) {
                    case CAR:
                        segmentsCar.add(segment);
                        break;
                    case OV:
                        segmentsOV.add(segment);
                        break;
                    default:
                        segmentsVulnerable.add(segment);
                        break;
                }

                // TODO: This gives rise to one problem: if we do this and end up adding it to
                // segmentsOV and we have !Settings.OVOnlySpawnInOVLane, then this lane will be
                // double counted and thus have a slightly higher chance of spawning here
                if (segment.trafficType == TrafficType.CAR) {
                    // We need to see if at the intersection this segment splits into car & OV, if
                    // so we can allow buses to spawn in this lane (even if
                    // Settings.OVOnlySpawnInOVLane == true)
                    Segment temp = segment;
                    while (temp.segmentsNextOptions.size() == 1) {
                        temp = temp.segmentsNextOptions.iterator().next();
                    }
                    for (Segment s : temp.segmentsNextOptions) {
                        if (s.trafficType == TrafficType.OV) {
                            segmentsOV.add(segment);
                            break;
                        }
                    }
                }
            }
        }
        if (segmentsOV.size() == 0 && segmentsCar.size() == 0 && segmentsVulnerable.size() == 0)
            return null;

        TrafficType type = null;
        boolean rollVulnerable = !segmentsVulnerable.isEmpty() && Settings.vulnerableSpawnChance > 0;
        if (rollVulnerable) {
            if (random(1) < Settings.vulnerableSpawnChance) {
                // We set pedestrian as placeholder for a vulnerable user
                type = TrafficType.PEDESTRIAN;
            }
        }
        // We aren't vulnerable so now we decide if we are car or bus
        if (type == null) {
            type = TrafficType.CAR;
            boolean canSpawnOV = !segmentsOV.isEmpty() || (!segmentsCar.isEmpty() && !Settings.OVOnlySpawnInOVLane);

            // If we had to roll for vulnerability then we need to boost the chance of
            // getting OV in order for the true percentage to be equal to the setting. If we
            // never did the vulnerable user roll, then we just use the normal chance
            float denominator = rollVulnerable ? 1 - Settings.vulnerableSpawnChance : 1;
            if (canSpawnOV && random(1) < Settings.OVSpawnChance / denominator) {
                type = TrafficType.OV;
            }
        }

        RoadUser roadUser = null;
        if (type.isVulnerable()) {
            Segment segment = segmentsVulnerable.get(floor(random(0, segmentsVulnerable.size())));
            roadUser = new RoadUser(this, segment);
        } else if (type == TrafficType.OV) {
            if (Settings.OVOnlySpawnInOVLane) {
                Segment segment = segmentsOV.get(floor(random(0, segmentsOV.size())));
                roadUser = new RoadUser(this, segment);

                // Read the javadoc for the Settings.OVOnlySpawnInOVLane for why this would
                // happen. Set ovExlusive = true so that it must take that OV lane.
                if (segment.trafficType == TrafficType.CAR) {
                    roadUser.ovExclusive = true;
                    roadUser.setType(TrafficType.OV);
                }
            } else {
                ArrayList<Segment> options = new ArrayList<>(segmentsCar);
                options.addAll(segmentsOV);

                Segment segment = options.get(floor(random(0, options.size())));
                roadUser = new RoadUser(this, segment);
                roadUser.setType(TrafficType.OV);
            }
        } else {
            Segment segment = segmentsCar.get(floor(random(0, segmentsCar.size())));
            roadUser = new RoadUser(this, segment);
        }

        traffic.add(roadUser);
        return roadUser;
    }

    public RoadUser spawnTraffic(TrafficType type) {
        // TODO: update to also disallow spawning when another vehicle is already at the
        // beginning (and make sure OV people don't get put on a non-OV/car lane)
        Segment segment = segmentsOpening.get(type).get(floor(random(0, segmentsOpening.get(type).size())));
        RoadUser roadUser = new RoadUser(this, segment);
        if (random(1) < Settings.OVSpawnChance)
            roadUser.type = TrafficType.OV;
        traffic.add(roadUser);

        return roadUser;
    }

    /**
     * ovExclusive: if true, only OV vehicles can spawn in OV lanes (and cannot
     * spawn in car lanes)
     */
    public RoadUser spawnTraffic(TrafficType type, boolean ovExclusive) {
        // TODO: update to also disallow spawning when another vehicle is already at the
        // beginning (and make sure OV people don't get put on a non-OV/car lane)
        if ((type == TrafficType.OV && ovExclusive) || type != TrafficType.OV) {
            RoadUser roadUser = spawnTraffic(type);
            roadUser.ovExclusive = ovExclusive;
            return roadUser;
        }

        // What remains is OV vehicles with ovExclusive == false
        // So we need to either pick car lane or ov lane.
        ArrayList<Segment> allowableSegments = new ArrayList<Segment>();
        for (Segment segment : segmentsOpening.get(TrafficType.CAR)) {
            allowableSegments.add(segment);
        }
        for (Segment segment : segmentsOpening.get(TrafficType.OV)) {
            allowableSegments.add(segment);
        }

        Segment segment = allowableSegments.get(floor(random(0, allowableSegments.size())));
        RoadUser roadUser = new RoadUser(this, segment, true);
        roadUser.ovExclusive = ovExclusive;
        traffic.add(roadUser);

        return roadUser;
    }

    public void update(iVRI iVRI) {
        if (autoSpawnTraffic) {
            if (random(1) < 1.0f / (Settings.trafficSpawnInterval * 60)
                    && traffic.size() < Settings.maxTraffic) {
                spawnTraffic();
            }
        }

        for (int i = traffic.size() - 1; i >= 0; i--) {
            RoadUser roadUser = traffic.get(i);
            if (roadUser.update(iVRI)) {
                traffic.remove(i);
                delete(roadUser);
            }
        }
    }

    public void show() {
        for (RoadUser roadUser : traffic) {
            roadUser.show();
        }
    }

    public void mouseClicked() {
        if (mouseButton != LEFT)
            return;

        if (autoSpawnTraffic)
            return;

        if (builder.currentSegment == null && builder.currentAnchor == null &&
                segments != null) {
            Segment segment = builder.getHoveredSegment();
            if (segment == null)
                return;

            PVector closestNode = null;
            float closestDistance = Float.MAX_VALUE;
            int closestIndex = -1;
            for (int i = 0; i < segment.path.size(); i++) {
                PVector node = segment.path.get(i);
                float distance = PVector.dist(mouse, node);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    closestNode = node;
                    closestIndex = i;
                }
            }

            RoadUser roadUser = new RoadUser(this, segment);
            roadUser.targetSegmentIndex = closestIndex + 1;
            roadUser.pos = closestNode.copy();
            roadUser.heading = PVector.sub(segment.getNode(closestIndex + 1),
                    segment.getNode(closestIndex - 1))
                    .heading();
            roadUser.speed = 0;

            traffic.add(roadUser);
        }
    }
}
