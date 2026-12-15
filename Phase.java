import library.core.*;
import java.util.*;

class Phase extends PComponent implements EventIgnorer {
    int id;
    String name;

    iVRI iVRI;
    Sketch sketch;

    ArrayList<Movement> movements;

    public Phase(int id, String name, iVRI iVRI, Sketch sketch) {
        this.id = id;
        this.name = name;
        this.iVRI = iVRI;
        this.sketch = sketch;

        movements = new ArrayList<>();
    }
}
