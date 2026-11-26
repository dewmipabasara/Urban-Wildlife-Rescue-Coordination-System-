package rescue.ui;

import java.util.ArrayList;
import java.util.List;

import rescue.service.IncidentReport;

/**
 * Supplies ready-made incident reports used to demonstrate concurrent report processing
 * (menu option 10). Includes deliberately invalid reports so that
 * error handling inside worker threads can be seen.
 *
 * @author RGU ID 2522837
 */
public final class SampleReports {

    private SampleReports() {
        // utility class
    }

    /**
     * @param validCount how many valid reports to include (templates repeat if more than 12 are requested)
     * @param withErrors if true, two invalid reports (unknown animal type, missing location) are appended
     */
    public static List<IncidentReport> build(int validCount, boolean withErrors) {
        List<IncidentReport> templates = List.of(
                r("bird", "Blackbird", "injured", "Hazlehead Park, Aberdeen", "1", "no", "", "Walk-in caller", "07700 900101"),
                r("mammal", "Badger", "injured", "Anderson Drive dual carriageway", "1", "yes", "Animal carrier", "Taxi driver", "07700 900102"),
                r("bird", "Pigeon", "trapped", "Netting on King Street flats roof", "2", "no", "Ladder", "Resident", "resident@example.com"),
                r("reptile", "Grass snake", "displaced", "Back garden, Bieldside", "1", "no", "", "Homeowner", "07700 900104"),
                r("amphibian", "Smooth newt", "trapped", "Underpass drain, Bridge of Dee", "5", "no", "Net", "Cyclist", "07700 900105"),
                r("mammal", "Hedgehog", "abandoned", "Allotments, Tillydrone", "3", "no", "", "Allotment holder", "07700 900106"),
                r("bird", "Mallard ducklings", "displaced", "Canal-side path, Gordon's Mill", "7", "yes", "Net", "Jogger", "07700 900107"),
                r("mammal", "Fox", "trapped", "Railway fence, Ferryhill", "1", "yes", "Heavy gloves", "Network Rail staff", "rail.ops@example.com"),
                r("bird", "Buzzard", "injured", "Tree in Kingswells", "1", "no", "Climbing equipment", "Dog walker", "07700 900109"),
                r("reptile", "Slow worm", "injured", "Lawn, Mannofield", "1", "no", "", "Gardener", "07700 900110"),
                r("mammal", "Roe deer fawn", "abandoned", "Golf course, Balgownie", "1", "no", "", "Greenkeeper", "07700 900111"),
                r("bird", "Swift", "displaced", "Shop doorway, Union Street", "1", "no", "", "Shopper", "07700 900112"));
        List<IncidentReport> list = new ArrayList<>();
        for (int i = 0; i < validCount; i++) {
            list.add(templates.get(i % templates.size()));
        }
        if (withErrors) {
            list.add(r("dragon", "", "injured", "Castlegate", "1", "no", "", "Prankster", "07700 900199"));
            list.add(r("bird", "Sparrow", "injured", "   ", "1", "no", "", "Passer-by", "07700 900198"));
        }
        return list;
    }

    private static IncidentReport r(String type, String species, String condition, String location, String count,
                                    String danger, String special, String reporter, String contact) {
        return new IncidentReport(type, species, condition, location, count, danger, special, reporter, contact, false);
    }
}
