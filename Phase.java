import library.core.*;
import java.util.*;

class Phase extends PComponent implements EventIgnorer, Saveable {
    int id;
    String name;

    iVRI iVRI;
    Sketch sketch;

    ArrayList<Movement> movements;

    float durationMin;
    float durationMax;

    public Phase(int id, String name, iVRI iVRI, Sketch sketch) {
        this.id = id;
        this.name = name;
        this.iVRI = iVRI;
        this.sketch = sketch;

        movements = new ArrayList<>();

        durationMin = Settings.phaseDurationMinimum;
        durationMax = Settings.phaseDurationMaximum;
    }

    public String generateSaveString() {
        String output = "";
        output += id + "\n";
        output += name + "\n";
        output += durationMin + "\n";
        output += durationMax + "\n";

        output += "m";
        for (Movement movement : movements) {
            output += movement.id + " ";
        }
        output = output.trim();
        output += "\n";

        return output;
    }

    public static void loadIntersection(Sketch sketch, String pathToData) {
        String[] data = Helper.loadStrings(pathToData);
        if (data.length == 1)
            return;
        int count = 0;

        while (count < data.length) {
            int id = Integer.parseInt(data[count]);
            count++;

            String name = String.valueOf(data[count]);
            count++;

            float durationMin = Float.parseFloat(data[count]);
            count++;

            float durationMax = Float.parseFloat(data[count]);
            count++;

            ArrayList<Movement> movements = new ArrayList<>();
            movements.addAll(getMovements(sketch, data[count]));
            count++;

            Phase phase = new Phase(id, name, sketch.iVRI, sketch);
            phase.durationMin = durationMin;
            phase.durationMax = durationMax;
            phase.movements = movements;
            sketch.iVRI.phases.add(phase);

            // Increase count to skip empty line
            count++;
        }
    }

    private static ArrayList<Movement> getMovements(Sketch sketch, String lineString) {
        String[] line = lineString.substring(1).split(" ");
        ArrayList<Movement> movements = new ArrayList<>();
        for (String str : line) {
            if (str.length() == 0)
                continue;

            int movementID = Integer.parseInt(str);
            movements.add(findMovement(sketch, movementID));
        }

        return movements;
    }

    private static Movement findMovement(Sketch sketch, int id) {
        for (Movement movement : sketch.iVRI.movements) {
            if (movement.id == id) {
                return movement;
            }
        }
        System.err.println("Couldn't find movement in Movement.findMovement for segment id " + id);
        return null;
    }
}
