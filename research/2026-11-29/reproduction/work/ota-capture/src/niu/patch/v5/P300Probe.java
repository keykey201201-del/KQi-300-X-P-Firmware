package niu.patch.v5;

/** Original-report inputs and explicitly marked hypotheses; HTTP lookup only, same owned vehicle. */
public final class P300Probe {
    public static final String REPORT="https://device.report/m/89780c9ab7e26190dba04762335495ef789da22882cd612a4cbe7894e07cd48b.pdf";
    public static final String OWNER="https://www.escooter-treff.de/threads/niu-kqi-300-p-x-firmware.19687/post-425988";
    // label, endpoint, MCU software, MCU hardware, encryption, device assignment
    public static final String[][] CASES={
      {"300P US · Prüfbericht exakt · P01 / D05","checkupdate","KBE13D05","KBE13P01","2","ECU_BT,DB,FOC,BMS"},
      {"300P US · belegte Hardware / ältere D03 vermutet","checkupdate","KBE13D03","KBE13P01","2","ECU_BT,DB,FOC,BMS"},
      {"300P DE · Nutzer-D03 / P01 regional abgeleitet","checkupdate","KBE38D03","KBE38P01","2","ECU_BT,DB,FOC,BMS"},
      {"300P EU · D03 / P01 regional abgeleitet","checkupdate","KBE01D03","KBE01P01","2","ECU_BT,DB,FOC,BMS"},
      {"300P DE · Nutzer-D03 / P02 Revision vermutet","checkupdate","KBE38D03","KBE38P02","2","ECU_BT,DB,FOC,BMS"},
      {"300P US · D03 / P02 Revision vermutet","checkupdate","KBE13D03","KBE13P02","2","ECU_BT,DB,FOC,BMS"},
      {"300P EU · D03 / P02 Revision vermutet","checkupdate","KBE01D03","KBE01P02","2","ECU_BT,DB,FOC,BMS"},
      {"300P US · Prüfbericht exakt · nur FOC","checkupdate","KBE13D05","KBE13P01","2","FOC"},
      {"300P DE · regionale P01 / Nutzer-D03 · nur FOC","checkupdate","KBE38D03","KBE38P01","2","FOC"},
      {"300P EU · regionale P01 / D03 · nur FOC","checkupdate","KBE01D03","KBE01P01","2","FOC"},
      {"300P US · belegtes Paar · ohne Fahrzeugkennung","checkupdate","KBE13D05","KBE13P01","2","FOC"},
      {"300P US · ältere D03 · ohne Fahrzeugkennung","checkupdate","KBE13D03","KBE13P01","2","FOC"},
      {"300P DE · Nutzer-D03 · ohne Fahrzeugkennung","checkupdate","KBE38D03","KBE38P01","2","FOC"},
      {"300P EU · D03 · ohne Fahrzeugkennung","checkupdate","KBE01D03","KBE01P01","2","FOC"}
    };
    public static final String[] EVIDENCE={
      "Exact 300P model-difference table: GTSL2025070218F01, 2025-06-16, pp.5-6, hardware KBE13P01, software KBE13D05. Engineering sample; not universal production stock proof. "+REPORT,
      "KBE13P01 directly documented in report; KBE13D03 is a hypothetical older software input, not verified as a 300P release. "+REPORT,
      "300P owner kosta.dxs reports KBE38D03 on 2025-02-14. KBE38P01 is a DE-prefix inference from reported US hardware, not independently documented. "+OWNER,
      "EU Kbe01do3 appears in an owner reply, normalized to KBE01D03; model/stock certainty limited. KBE01P01 is a regional inference from US report, not independently documented. https://www.reddit.com/r/ElectricScooters/comments/1jjqrd7",
      "300P owner reports DE KBE38D03; hardware KBE38P02 is an unverified regional/revision hypothesis.",
      "Both older US D03 and hardware revision P02 are hypotheses; no proof that this firmware pair was released.",
      "EU region and hardware revision P02 are hypotheses; no proof that this pair was released.",
      "Exact pair from 300P report, with FOC-only query to avoid dependence on other modules. "+REPORT,
      "DE software from direct 300P owner report; regional P01 hardware inference; FOC-only metadata query.",
      "EU software owner-report candidate; regional P01 inference; FOC-only metadata query.",
      "Exact US pair from manufacturer report. Vehicle SN deliberately omitted only from HTTP payload to test whether model metadata can be queried without a bound 300P. No account or vehicle cache change. "+REPORT,
      "US report hardware P01, hypothetical older software D03; vehicle SN omitted from HTTP payload only.",
      "DE owner-reported software D03, region-inferred P01 hardware; vehicle SN omitted from HTTP payload only.",
      "EU software candidate and region-inferred P01 hardware; vehicle SN omitted from HTTP payload only."
    };
    public static String start(int index)throws Exception {
        if(index<0||index>=CASES.length)throw new IllegalArgumentException("Unbekanntes 300P-Profil");
        return ExpandedProbe.send(index,CASES[index],"p300_original_version_lookup",EVIDENCE[index],index<10);
    }
    private P300Probe(){}
}
