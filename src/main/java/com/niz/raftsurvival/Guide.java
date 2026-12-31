package com.niz.raftsurvival;

import java.util.List;

/** The words of the guide book. */
final class Guide {
    static final List<String> PAGES = List.of(
            "BUKU PANDUAN\nRaft Survival\n\n1. Mula\n2. Kapal\n3. Enjin\n4. Bocor\n5. Navigasi\n6. Hidup di laut\n7. Bahaya\n8. Resipi",
            "MULA\n\nBina rakit dari papan. Letak Steering Wheel.\n\nKlik kanan setir: pasang kapal / pandu.\nShift + klik: menu.\n\nWASD jalan, Shift lepas.",
            "KAPAL\n\nSail: laju, tanpa fuel.\nMast: Sail yang kena Mast lagi laju.\nRudder: belok lagi laju.\nAnchor: ikat tali ke Winch, pasang Engkol. Tekan R.",
            "KAPAL BESAR\n\n1000 blok ke atas perlu Floater (1 setiap 100 blok).\nIron Hull lagi kuat tapi berat.",
            "ENJIN\n\nAtas: Oil.\nBawah: Coal.\nSambung Propeller guna Pipe.\n\nFuel Tank + Pipe: enjin diisi sendiri.",
            "BOCOR\n\nBocor bila langgar, ribut atau kena shark.\n\nRepair Hammer pada setir / pam: tutup lubang (1 papan).\nBilge Pump: buang air.",
            "BOCOR\n\nPam disambung Pipe ke enjin: pam sendiri.\n\nAir 100%: tenggelam. Pam bawah 70% untuk timbul.",
            "NAVIGASI\n\nSextant: posisi, pulau, wreck.\nSpyglass: tengok arah.\nCompass: pegang.\nO / U: zoom.\nK: ombak on/off.",
            "HIDUP DI LAUT\n\nMinum Fresh Water.\nFishing Net, Rain Collector, Purifier, Drying Rack, Grill.\n\nHook: tahan klik, lepas. Tarik barang.",
            "BAHAYA\n\nShark: gigit perenang, langgar kapal. Lawan guna Spear.\n\nBarometer: bila ribut datang.",
            "BAHAYA\n\nRibut: petir boleh sambar Mast.\n\nLetak Lightning Rod atas kapal supaya selamat.",
            "RESIPI\n\nSetir: 4 stick, 1 papan, 1 gold, 3 fence gate\nOil: coal + dried kelp\nRope: 3 string\nMast: 3 log\nSpear: 2 stick + iron",
            "RESIPI\n\nHammer: 3 iron + 2 stick\nPipe: copper, scrap, copper\nPam: stick, 3 copper, 1 iron\nBarometer: 3 copper, 1 glass, 1 redstone");

    private Guide() {}
}
