# ArcaneVault-testing — Experimental Enchantment Bench

> **Status:** Kumpulan ide eksperimen / belum mendapat ACC desain. Dokumen ini adalah tempat eksplorasi, bukan daftar fitur yang dijanjikan masuk ke ArcaneVault.
>
> **Pemisahan dokumen:**
> - `ArcaneVault_idea.md` menyimpan enchantment yang telah dipilih Usuup dan keputusan desain yang sudah disetujui.
> - Dokumen ini menyimpan kandidat, variasi, dan inspirasi yang masih perlu dibahas.
> - Kandidat hanya boleh dipindahkan ke register utama setelah Usuup memberi ACC.
> - Tidak ada izin coding yang diberikan hanya dengan mencantumkan ide di sini.

## Prinsip pengembangan kandidat

Setiap kandidat perlu diperiksa berdasarkan:
1. Identitas mekanik yang berbeda dari enchantment vanilla dan fitur ArcaneVault yang sudah ada.
2. Kegunaan nyata dalam survival atau eksplorasi, bukan sekadar bonus angka.
3. Syarat aktivasi, batas, cooldown, biaya, dan kemungkinan abuse.
4. Kompatibilitas dengan item, enchantment, mob, blok, dimensi, multiplayer, serta mod lain.
5. Kelayakan implementasi Fabric dan dampak performa.
6. Apakah visual/audio feedback diperlukan dan apakah dapat dibuat tanpa mengganggu permainan.

Nama di bawah adalah *working title*. Nama, target item, dan deskripsi mekanik masih dapat berubah.

---

# A. Exploration & Sensory

## 1. Echolocator
- **Target sementara:** Helmet.
- **Inspirasi:** Ekolokasi kelelawar.
- **Gagasan:** Mengirim pulsa suara berkala yang membantu pemain mengenali rongga, lorong, atau ruang kosong di sekitar.
- **Batas konsep:** Tidak menunjukkan bijih, peti, entitas tersembunyi, atau isi blok secara langsung. Fokus pada bentuk ruang.
- **Belum diputuskan:** Jangkauan, interval pulsa, cara membaca hasil, biaya, dan kondisi lingkungan yang mengganggu pantulan.

## 2. Glowcap
- **Target:** Helmet.
- **Level maksimum:** I.
- **Status:** Desain telah mendapat ACC Usuup; catatan lengkap ada pada bagian I.52.
- **Mekanik ACC:** Dynamic light setara torch vanilla (light level 14), dengan toggle manual. Cahaya hanya aktif ketika ambient light level 0–7. Cahaya Glowcap sendiri tidak dihitung sebagai ambient light.
- **Biaya:** 1 Leyline XP setiap 2 menit (120 detik) selama efek cahaya benar-benar aktif.
- **Area terang:** Efek berhenti sementara dan konsumsi XP ikut berhenti, tetapi toggle tetap ON agar dapat aktif kembali ketika gelap.
- **Leyline XP habis:** Cahaya berhenti bekerja. Toggle OFF juga menghentikan cahaya dan konsumsi.
- **Catatan:** ACC desain bukan ACC coding; detail teknis dynamic light, kompatibilitas, dan performa tetap perlu diverifikasi.

## 3. Aquifer Sense
- **Target sementara:** Shovel.
- **Inspirasi:** Pencarian sumber air dan gejala lingkungan bawah tanah.
- **Gagasan:** Memberi petunjuk suara atau getaran ketika sumber air bawah tanah berada dalam jarak tertentu.
- **Belum diputuskan:** Apakah mendeteksi water block, aquifer, atau cave yang memiliki air; jangkauan dan tingkat presisi petunjuk.

## 4. Astrolabe
- **Target sementara:** Compass atau Spyglass.
- **Inspirasi:** Instrumen navigasi astronomi kuno.
- **Gagasan:** Membantu membaca arah, waktu, atau fase langit berdasarkan pengamatan Matahari dan Bulan.
- **Belum diputuskan:** Informasi yang benar-benar berguna di luar tampilan jam/kompas vanilla dan bentuk interaksi pemain.

## 5. Surveyor
- **Target sementara:** Spyglass.
- **Inspirasi:** Survei wilayah dan katalog alam.
- **Gagasan:** Mencatat flora, fauna, atau landmark yang pertama kali diamati pemain dalam jurnal penemuan.
- **Belum diputuskan:** Kategori yang dicatat, syarat pengamatan, cakupan penyimpanan, dan manfaat gameplay dari koleksi.

## 6. Trailkeeper
- **Target sementara:** Boots.
- **Inspirasi:** Penanda jalur dan navigasi ekspedisi.
- **Gagasan:** Membuat jejak sementara yang membantu pemain mengenali jalur yang telah dilalui, terutama di gua.
- **Belum diputuskan:** Apakah jejak menunjukkan arah pulang, titik awal, atau seluruh lintasan; durasi, kepadatan, dan tampilan multiplayer.

## 7. Lost & Found
- **Target sementara:** Compass.
- **Inspirasi:** Pencarian barang yang hilang.
- **Gagasan:** Menunjukkan arah menuju lokasi kematian terakhir atau item milik pemain yang baru saja terjatuh.
- **Belum diputuskan:** Target yang diprioritaskan, masa berlaku, dukungan beberapa lokasi, dimensi berbeda, dan perilaku setelah item ditemukan.

## 8. Colony Sense
- **Target sementara:** Boots.
- **Inspirasi:** Sistem peringatan koloni semut dan perilaku hewan sosial.
- **Gagasan:** Memberi peringatan ketika pemain mendekati ancaman atau perubahan medan yang berbahaya.
- **Belum diputuskan:** Ancaman apa yang dapat dideteksi, radius, false positive, dan bentuk peringatan.

## 9. Deep Echo
- **Target sementara:** Helmet.
- **Inspirasi:** Ekolokasi dan sonar bawah air.
- **Gagasan:** Mengirim pulsa di bawah air untuk memberi gambaran rongga udara atau kontur ruang di sekitar pemain.
- **Batas konsep:** Tidak menjadi X-ray bawah air atau alat pencari loot otomatis.
- **Belum diputuskan:** Perbedaan dari Echolocator, jangkauan, dan cara visualisasi.

## 10. Stormglass
- **Target sementara:** Spyglass.
- **Inspirasi:** Instrumen pengamatan cuaca dan tekanan atmosfer.
- **Gagasan:** Memberi petunjuk tentang kondisi cuaca yang sedang berlangsung atau perubahan cuaca yang akan datang.
- **Belum diputuskan:** Apakah memakai cuaca vanilla saja atau sistem prakiraan khusus, serta seberapa jauh prediksinya.

---

# B. Movement & Traversal

## 11. Gecko Grip
- **Target sementara:** Boots.
- **Inspirasi:** Daya lekat kaki cicak.
- **Gagasan:** Membantu pemain menahan posisi di permukaan vertikal untuk waktu singkat dan melakukan tolakan dari dinding.
- **Batas konsep:** Bukan kemampuan memanjat tanpa batas.
- **Belum diputuskan:** Blok yang dapat digunakan, durasi menempel, biaya, cooldown, dan interaksi dengan fall damage.

## 12. Current Rider
- **Target sementara:** Boots.
- **Inspirasi:** Arus sungai dan pergerakan fluida.
- **Gagasan:** Meningkatkan mobilitas ketika berenang atau bergerak mengikuti aliran air.
- **Belum diputuskan:** Definisi arus di Minecraft, apakah perlu sistem arus khusus, dan bagaimana membedakan gerakan searah/berlawanan arus.

## 13. Buoyancy
- **Target sementara:** Chestplate.
- **Inspirasi:** Daya apung.
- **Gagasan:** Membantu pemain kembali mengapung ke permukaan air, tetapi tetap memungkinkan pemain menyelam secara sengaja.
- **Belum diputuskan:** Kekuatan gaya apung, input untuk menyelam, interaksi dengan beban/equipment, dan keseimbangan di bawah air.

## 14. Springheel
- **Target sementara:** Boots.
- **Inspirasi:** Pegas dan penyimpanan energi dari benturan.
- **Gagasan:** Pendaratan yang memenuhi syarat mengumpulkan muatan untuk satu lompatan berikutnya.
- **Batas konsep:** Tidak menghapus fall damage dan tidak memberi lompatan tanpa batas.
- **Belum diputuskan:** Ambang pendaratan, jumlah muatan, kekuatan lompatan, serta pengaruh enchantment movement lain.

## 15. Quietstep
- **Target sementara:** Boots.
- **Inspirasi:** Langkah senyap dan teknik bergerak tanpa menarik perhatian.
- **Gagasan:** Mengurangi getaran atau suara langkah yang dapat dideteksi oleh mekanik sensor tertentu.
- **Belum diputuskan:** Apakah hanya memengaruhi Sculk, mob, atau seluruh sistem suara; konflik dengan Swift Sneak dan batas efektivitas.

## 16. Courier Step
- **Target sementara:** Boots.
- **Inspirasi:** Ketahanan pelari jarak jauh dan ritme perjalanan.
- **Gagasan:** Memberi bonus mobilitas kecil setelah pemain bergerak konsisten dalam perjalanan panjang.
- **Belum diputuskan:** Jenis gerakan yang dihitung, akumulasi, decay, batas maksimum, dan apakah berhenti atau berbelok mengubah bonus.

---

# C. Nature, Farming & Animal Care

## 17. Pollinator
- **Target sementara:** Hoe.
- **Inspirasi:** Hubungan bunga, lebah, dan penyerbukan.
- **Gagasan:** Memberi bonus pertumbuhan tanaman ketika terdapat bunga atau penyerbuk dalam lingkungan yang sesuai.
- **Belum diputuskan:** Tanaman yang didukung, radius, kebutuhan lebah, dan batas bonus.

## 18. Mycelial Network
- **Target sementara:** Hoe.
- **Inspirasi:** Jaringan fungi dan pertukaran nutrisi di ekosistem.
- **Gagasan:** Menghubungkan petak tanaman yang berdekatan sehingga jaringan yang terawat memberi manfaat pertumbuhan.
- **Belum diputuskan:** Blok penghubung, syarat jaringan, jangkauan, dan cara mencegah scan area besar.

## 19. Sunward
- **Target sementara:** Hoe.
- **Inspirasi:** Fototropisme dan kebutuhan cahaya tanaman.
- **Gagasan:** Memberi manfaat pada tanaman yang tumbuh dalam kondisi cahaya dan paparan langit yang sesuai.
- **Belum diputuskan:** Apakah memengaruhi kecepatan tumbuh, hasil panen, atau keduanya; hubungan dengan light level vanilla.

## 20. Seedkeeper
- **Target sementara:** Hoe atau Shears.
- **Inspirasi:** Seleksi dan penyimpanan benih.
- **Gagasan:** Membantu mempertahankan benih saat memanen tanaman matang, dengan peluang replant yang dibatasi.
- **Belum diputuskan:** Tanaman yang didukung, peluang, biaya, dan interaksi dengan Fortune serta loot table.

## 21. Serotiny
- **Target sementara:** Shears atau Axe.
- **Inspirasi:** Tumbuhan yang melepaskan biji setelah paparan panas atau kebakaran.
- **Gagasan:** Tumbuhan tertentu di lingkungan bekas kebakaran dapat menghasilkan lebih banyak benih atau sapling.
- **Belum diputuskan:** Definisi bekas kebakaran, jenis tanaman, jendela waktu, dan apakah sistem perlu mencatat riwayat blok.

## 22. Forager
- **Target sementara:** Shears.
- **Inspirasi:** Pengumpulan hasil tanaman liar.
- **Gagasan:** Membantu mengumpulkan hasil alam seperti berry, bunga, atau jamur dengan peluang tambahan yang dibatasi.
- **Belum diputuskan:** Daftar tanaman, jenis hasil tambahan, cooldown, dan kompatibilitas loot.

## 23. Shepherd
- **Target sementara:** Boots atau Lead.
- **Inspirasi:** Penggembalaan dan perilaku kawanan.
- **Gagasan:** Membuat hewan jinak lebih mudah mengikuti pemain dan mengatur jarak mengikuti.
- **Belum diputuskan:** Hewan yang didukung, radius, prioritas target, dan interaksi dengan breeding atau leash vanilla.

## 24. Caretaker
- **Target sementara:** Chestplate.
- **Inspirasi:** Perawatan hewan dan perlindungan makhluk jinak.
- **Gagasan:** Hewan jinak di sekitar pemain dapat pulih perlahan ketika kondisi mereka aman.
- **Belum diputuskan:** Hewan yang didukung, jarak, syarat aman, laju pemulihan, dan pembatas cooldown.

## 25. Compost
- **Target sementara:** Hoe.
- **Inspirasi:** Pengomposan bahan organik.
- **Gagasan:** Aktivitas memanen tanaman matang mengumpulkan muatan kompos yang dapat membantu pertumbuhan tanaman berikutnya.
- **Belum diputuskan:** Aktivitas penghasil muatan, cara menggunakannya, batas penyimpanan, dan kemungkinan eksploitasi farm otomatis.

---

# D. Fishing & Aquatic

## 26. Fishfinder
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Sonar pencari ikan.
- **Gagasan:** Mengirim pulsa yang memberi petunjuk tentang keberadaan ikan di sekitar pemain.
- **Belum diputuskan:** Apakah memengaruhi ikan sungguhan atau hanya memberi feedback terhadap peluang memancing.

## 27. Treasureline
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Sistem peti harta karun memancing pada game simulasi.
- **Gagasan:** Membuka progres tambahan yang dapat memengaruhi peluang memperoleh treasure.
- **Belum diputuskan:** Hubungan dengan Luck of the Sea, Lure, peluang maksimum, dan cara pemain membangun progres.

## 28. Deepcatch
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Perbedaan ekosistem berdasarkan kedalaman air.
- **Gagasan:** Mengubah hasil pancing berdasarkan kedalaman atau jenis perairan.
- **Belum diputuskan:** Kedalaman minimum, biome, daftar loot, dan interaksi dengan loot table vanilla.

## 29. Stormcatch
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Perubahan aktivitas perairan saat hujan atau badai.
- **Gagasan:** Membuka bonus memancing pada kondisi cuaca tertentu.
- **Belum diputuskan:** Cuaca yang memenuhi syarat, besar bonus, cooldown, dan apakah berlaku pada semua biome.

## 30. Riverkeeper
- **Target sementara:** Boots.
- **Inspirasi:** Navigasi dan perlindungan saat mengikuti aliran sungai.
- **Gagasan:** Memberi manfaat mobilitas kecil ketika bergerak di sungai atau mengikuti arus alami.
- **Belum diputuskan:** Definisi sungai, kebutuhan sistem arus, dan perbedaan dari Depth Strider.

## 31. Salvage Hook
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Salvage dan pengambilan barang yang tercecer di air.
- **Gagasan:** Membantu mengambil kembali item milik pemain yang jatuh ke air.
- **Belum diputuskan:** Kepemilikan item, batas waktu, jangkauan, dan keamanan multiplayer agar tidak mengambil item pemain lain.

## 32. Moonphase
- **Target sementara:** Fishing Rod.
- **Inspirasi:** Pengaruh siklus Bulan pada aktivitas perairan.
- **Gagasan:** Peluang atau jenis hasil pancing berubah berdasarkan fase Bulan Minecraft.
- **Belum diputuskan:** Fase yang menguntungkan, jenis loot, besaran perubahan, dan interaksi Luck of the Sea.

---

# E. Survival, Comfort & Utility

## 33. Magnetism
- **Target sementara:** Leggings.
- **Inspirasi:** Medan magnet dan gaya tarik.
- **Gagasan:** Memperbesar jangkauan penarikan item drop dan XP.
- **Belum diputuskan:** Radius, kekuatan, interaksi dengan Magnetism mod lain, dan apakah pemain dapat menonaktifkannya.

## 34. Hearthkeeper
- **Target sementara:** Chestplate.
- **Inspirasi:** Perapian sebagai tempat berlindung dan sumber kehangatan.
- **Gagasan:** Membantu menghemat kebutuhan makan atau memberi kenyamanan ketika pemain berada dekat sumber panas dan beristirahat.
- **Belum diputuskan:** Apa manfaat gameplay yang tidak menduplikasi efek potion atau sistem mod lain; definisi sumber panas dan kondisi istirahat.

## 35. Lotus Sheen
- **Target sementara:** Armor.
- **Inspirasi:** Efek daun lotus yang membuat air dan kotoran mudah terlepas dari permukaan.
- **Gagasan:** Memberi interaksi khusus dengan air atau kondisi basah.
- **Belum diputuskan:** Manfaat gameplay yang konkret; jangan berhenti pada efek kosmetik atau sekadar membersihkan visual armor.

## 36. Tardigrade Rest
- **Target sementara:** Chestplate.
- **Inspirasi:** Kemampuan organisme bertahan dalam kondisi ekstrem.
- **Gagasan:** Saat pemain diam dan memenuhi kondisi tertentu, perlindungan lingkungan meningkat sementara.
- **Belum diputuskan:** Jenis bahaya yang ditangani, waktu aktivasi, batas durasi, dan trade-off mobilitas.

## 37. Static Reservoir
- **Target sementara:** Armor.
- **Inspirasi:** Penyimpanan muatan listrik.
- **Gagasan:** Mengumpulkan energi dari badai petir atau sumber listrik tertentu untuk satu interaksi utilitas, misalnya pulsa redstone.
- **Belum diputuskan:** Sumber muatan, kapasitas, pelepasan, keselamatan pemain, dan aturan multiplayer.

## 38. Daily Portion
- **Target sementara:** Chestplate.
- **Inspirasi:** Jatah makanan dan persediaan harian.
- **Gagasan:** Menyediakan cadangan makanan kecil dengan batas penggunaan per siklus hari Minecraft.
- **Belum diputuskan:** Bentuk cadangan, jenis makanan, pembaruan harian, serta interaksi dengan hunger dan saturation vanilla.

---

# F. Cerita, Mitologi, dan Motif Budaya — Jalur Eksperimen

Bagian ini menyimpan motif alternatif yang berasal dari kisah, simbol, atau tradisi. Motif tidak harus menjadi enchantment tersendiri; sebagian dapat menjadi nama, tema visual, atau variasi dari kandidat A–E. Perlakukan sumber secara kontekstual dan hormat, terutama ketika mengambil inspirasi dari teks keagamaan.

## 39. Waylight
- **Inspirasi:** Tiang awan dan api sebagai penunjuk perjalanan dalam Exodus 13:21.
- **Gagasan:** Cahaya petunjuk menuju tempat istirahat atau tujuan yang telah ditandai.
- **Keterkaitan:** Dapat beririsan dengan Trailkeeper atau navigasi.

## 40. Colony Warning
- **Inspirasi:** Peringatan semut kepada koloninya dalam An-Naml 27:18.
- **Gagasan:** Peringatan dini ketika bahaya mendekat.
- **Keterkaitan:** Varian tematik Colony Sense.

## 41. Waterseeker
- **Inspirasi:** Kisah Hudhud dalam An-Naml 27:20–22.
- **Gagasan:** Memberi petunjuk tentang sumber air atau lokasi penting.
- **Keterkaitan:** Varian tematik Aquifer Sense; bukan kemampuan mendeteksi segala resource.

## 42. Rootweaver
- **Inspirasi:** Yggdrasil dan jaringan akar; hubungan ekosistem bawah tanah.
- **Gagasan:** Hubungan antartanaman atau pohon yang memberikan manfaat ketika jaringan dipelihara.
- **Keterkaitan:** Varian tematik Mycelial Network.

## 43. Ruru's Mercy
- **Inspirasi:** Kisah Ruru Deer dalam tradisi Jataka.
- **Gagasan:** Membantu menyelamatkan atau merawat hewan jinak.
- **Keterkaitan:** Varian tematik Caretaker.

## 44. Anansi's Thread
- **Inspirasi:** Anansi dalam cerita rakyat Afrika Barat.
- **Gagasan:** Jejak perjalanan, benang penanda, atau jaringan tali sementara untuk eksplorasi.
- **Belum diputuskan:** Apakah mekaniknya navigasi, traversal, atau utility; jangan mengunci bentuk hanya berdasarkan nama.

## 45. Renewal
- **Inspirasi:** Motif regenerasi dan pemulihan dalam simbol Wedjat dan Scarab Mesir kuno.
- **Gagasan:** Pemulihan bertahap dengan syarat tertentu dan trade-off yang jelas.
- **Batas konsep:** Harus memiliki identitas yang berbeda dari Mending, Regeneration, dan Gambler.

## 46. Dragon Pearl
- **Inspirasi:** Simbol naga Tiongkok dan hubungan naga dengan hujan atau air dalam sejumlah tradisi.
- **Gagasan:** Interaksi dengan hujan, air, atau cuaca.
- **Belum diputuskan:** Fungsi spesifik dan sumber tradisi yang akan dijadikan rujukan.

## 47. Lotus Cycle
- **Inspirasi:** Bunga lotus dan siklus harian.
- **Gagasan:** Efek berbeda berdasarkan siang dan malam.
- **Keterkaitan:** Varian tematik Lotus Sheen atau Sunward.

## 48. Antikythera
- **Inspirasi:** Mekanisme roda gigi astronomi kuno.
- **Gagasan:** Membantu membaca atau memprediksi fase Bulan, waktu, dan siklus dunia.
- **Keterkaitan:** Varian tematik Astrolabe.

## 49. Tool Spirit
- **Inspirasi:** Tsukumogami, motif folklor Jepang tentang benda yang memperoleh kisah atau sifat setelah digunakan lama.
- **Gagasan:** Perkakas menyimpan riwayat penggunaan dan memperoleh perubahan feedback visual.
- **Belum diputuskan:** Apakah ada manfaat gameplay selain visual dan bagaimana membedakannya dari level/XP item.

## 50. Sunwake
- **Inspirasi:** Kisah Māui yang memperlambat perjalanan Matahari.
- **Gagasan:** Efek yang berkembang berdasarkan siklus Matahari atau paparan cahaya.
- **Keterkaitan:** Varian tematik Sunward atau Moonphase.

---

# G. Kandidat yang Layak Ditinjau Lebih Dulu

Urutan ini hanya prioritas riset, bukan ranking kualitas final atau persetujuan desain.

| Prioritas | Kandidat | Alasan ditinjau |
|---:|---|---|
| 1 | Echolocator | Utility eksplorasi yang berbeda dari mining enchantment dan dapat dibatasi agar bukan X-ray. |
| 2 | Gecko Grip | Mengubah cara pemain bergerak dan membaca medan. |
| 3 | Lost & Found | Masalah survival yang jelas dan manfaatnya mudah dipahami. |
| 4 | Surveyor | Dapat memberi tujuan eksplorasi jangka panjang. |
| 5 | Stormglass / Stormcatch | Kandidat cuaca yang masih eksperimen; harus tetap berbeda dari Thermal Glide dan Tailwind yang sudah mendapat ACC konsep. |
| 6 | Trailkeeper | Membantu orientasi di area luas dan gua. |
| 7 | Mycelial Network | Memperkenalkan pertanian yang bergantung pada ekosistem. |
| 8 | Caretaker | Memperluas interaksi pemain dengan hewan. |
| 9 | Treasureline | Memberi progres memancing tanpa hanya menambah angka loot. |
| 10 | Astrolabe | Berpotensi menjadi utility navigasi yang khas Minecraft. |

## H. Prosedur promosi ke ArcaneVault utama

Sebelum kandidat dipindahkan ke `ArcaneVault_idea.md`, lakukan langkah berikut:

1. Pilih kandidat yang ingin dibahas Usuup.
2. Cari referensi tambahan dan bandingkan dengan vanilla, mod populer, serta game lain agar tidak menduplikasi mekanik tanpa alasan.
3. Buat proposal mekanik dengan aktivasi, batas, level, trade-off, kompatibilitas, feedback, dan edge case.
4. Tinjau kompleksitas implementasi serta dampak performa dan multiplayer.
5. Tunggu ACC Usuup untuk konsep/desain.
6. Setelah ACC, pindahkan spesifikasi yang dipilih ke register utama. ACC desain tidak otomatis menjadi izin coding.

---

*Status dokumen: eksperimen dan brainstorming. Tidak ada kandidat di dokumen ini yang telah mendapat ACC desain atau ACC coding.*

---

# I. Kandidat Enchantment Armor — Fokus 2.9.0

> **Status:** Catatan konsep hasil pembahasan Usuup. Keputusan yang sudah dijelaskan secara eksplisit ditulis sebagai arah desain; bagian yang belum dibahas tetap terbuka. Status persetujuan berbeda per kandidat: Glowcap telah mendapat ACC desain final; kandidat lainnya masih menunggu ACC. Seluruh kandidat tetap **belum ACC coding**. ACC desain bukan izin implementasi.

## 51. Echolocator — Entity Radar

- **Target:** Semua jenis helmet.
- **Konsep terbaru:** Mengubah konsep sonar rongga bawah tanah menjadi radar yang mendeteksi entitas di sekitar pemain.
- **Jangkauan:** Radius 30 blok berbentuk bola 3D (sumbu X, Y, dan Z), bukan kotak 30×30×30. Kandidat di luar jarak Euclidean 30 blok tidak ditampilkan.
- **Target deteksi:** Semua mob dan pemain lain. Pemain yang memakai Echolocator sendiri tidak menjadi target.
- **Penanda kategori:**
  - Hostile mob: merah.
  - Neutral mob: kuning.
  - Passive mob: hijau.
  - Player: biru.
  - Neutral mob yang sedang agresif/menyerang pemain berubah menjadi merah selama kondisi agresif berlangsung.
- **Posisi radar:** Titik ditampilkan di sekitar crosshair/HUD, bukan ditempelkan pada koordinat dunia di layar. Posisi relatif menggambarkan arah entitas terhadap arah pandang pemain:
  - Atas: di depan.
  - Bawah: di belakang.
  - Kanan/kiri: di kanan/kiri.
  - Posisi diagonal menggambarkan arah diagonal.
  - Komponen vertikal juga harus terbaca, sehingga entitas yang berada lebih tinggi atau lebih rendah tidak diperlakukan seolah-olah berada pada bidang horizontal yang sama.
- **Pergerakan titik:** Titik mengikuti perubahan arah kamera secara halus. Saat pemain memutar kamera menuju entitas, titik bergeser secara bertahap menuju posisi depan; titik tidak terkunci pada posisi layar.
- **Penghalang:** Deteksi tetap bekerja menembus blok/dinding.
- **Informasi yang ditampilkan:** Hanya titik arah. Tidak menampilkan nama, identitas spesifik, atau jarak numerik entitas.
- **Pengelompokan:** Entitas dengan jenis yang sama dan berjarak maksimum 2 blok dapat digabung menjadi satu titik. Ukuran titik bertambah mengikuti jumlah entitas dalam kelompok. Jenis berbeda tetap menjadi titik terpisah meskipun berada di lokasi yang sama (contoh: Zombie dan Skeleton tidak digabung).
- **Prioritas performa:** Gunakan pemeriksaan kandidat yang hemat biaya. Arah desain jangkauan adalah filter bola 3D radius 30; implementasi dapat memakai pencarian kandidat berbasis bounding box lalu filter jarak kuadrat (*squared distance*) agar tidak perlu akar kuadrat pada setiap kandidat. Pembaruan radar tidak boleh memindai ulang dunia pada setiap frame render.
- **Hal teknis yang masih perlu diverifikasi:** interval pembaruan/cache, metode clustering yang efisien, klasifikasi entitas lintas mod, sinkronisasi multiplayer, serta aturan untuk entitas tak terlihat/spectator. Detail implementasi tidak boleh mengubah perilaku radar yang telah disepakati di atas.

## 52. Glowcap — Desain ACC final

- **Target:** Helmet.
- **Level maksimum:** I.
- **Efek:** Menghasilkan dynamic light di sekitar pemain dengan intensitas setara torch vanilla (light level 14).
- **Toggle:** Pemain dapat menyalakan atau mematikan Glowcap secara manual.
- **Syarat cahaya:** Efek hanya aktif ketika ambient light level berada pada rentang 0–7.
- **Pengecualian pemeriksaan cahaya:** Cahaya yang dihasilkan Glowcap sendiri tidak dihitung sebagai ambient light untuk menentukan apakah efek harus aktif. Ini mencegah efek nyala-mati berulang akibat cahayanya sendiri.
- **Biaya:** Mengonsumsi 1 Leyline XP setiap 2 menit (120 detik) selama cahaya Glowcap benar-benar aktif.
- **Area terang:** Ketika ambient light level berada di atas 7, cahaya Glowcap berhenti sementara dan konsumsi Leyline XP ikut berhenti. Toggle pemain tetap dalam keadaan ON sehingga efek dapat aktif kembali ketika kondisi gelap terpenuhi.
- **Leyline XP habis:** Cahaya berhenti bekerja sampai biaya dapat dipenuhi kembali.
- **Toggle OFF:** Tidak menghasilkan cahaya dan tidak mengonsumsi Leyline XP.
- **Status:** Desain telah mendapat ACC Usuup. Implementasi teknis dynamic light, kompatibilitas client/server, dan optimasi performa tetap harus diverifikasi tanpa mengubah perilaku desain yang disetujui.

## 53. Magnetism — Nama kerja, perlu diganti

- **Target sementara:** Leggings.
- **Konsep dasar:** Memperluas jangkauan pickup item drop dan tarikan XP orb.
- **Jangkauan ACC:** Jangkauan pickup item dan jangkauan tarikan XP masing-masing bertambah **1,5 blok dari mekanik vanilla**. Ini adalah bonus di atas jangkauan vanilla, bukan penggantian total jangkauan.
- **Arah revisi pickup:** Enchantment ditujukan untuk membantu mengambil loot dari aktivitas dunia, seperti mob drops, hasil mining, dan loot aktivitas lain.
- **Pengecualian penting:** Item yang sengaja dijatuhkan oleh pemain sendiri (misalnya untuk membuang barang atau menyortir inventory) tidak boleh ditarik kembali oleh enchantment.
- **Status nama:** "Magnetism" hanya nama kerja; nama pengganti belum dipilih.
- **Status loot table ACC:** Enchanted Book Magnetism I dapat ditemukan dengan peluang kecil pada Trial Chambers **Corridor Chest** dan **Supply Chest**. Tidak dimasukkan ke **Ominous Vault**.
- **Belum diputuskan:** Cara membedakan item hasil aktivitas dunia dari item yang sengaja dijatuhkan pemain, durasi/aturan pengecualian, detail perilaku tarikan item dan XP orb, serta interaksi multiplayer. Jangan mengasumsikan semua item entity boleh ditarik hanya berdasarkan jenis itemnya.

## 54. Tardigrade Rest — Nama kerja, konsep perlu ditinjau ulang

- **Target sementara:** Chestplate.
- **Inspirasi awal:** Ketahanan tardigrade terhadap kondisi ekstrem.
- **Konsep lama:** Perlindungan lingkungan sementara ketika pemain diam dan memenuhi kondisi tertentu.
- **Status nama:** "Tardigrade Rest" hanya nama kerja dan diminta untuk diganti.
- **Status mekanik:** Usuup membuka kemungkinan konsep ini untuk dipertimbangkan ulang; konsep lama belum dianggap final.
- **Belum diputuskan:** Identitas mekanik baru, ancaman/lingkungan yang ditangani, syarat aktivasi, durasi, trade-off, serta nama pengganti. Jangan mengunci konsep lama sebagai spesifikasi implementasi.



## Level dan Distribusi Loot — Catatan Lanjutan

- **Maksimum level:** Keempat kandidat armor pada bagian I ditetapkan memiliki maksimum **Level I**. Tidak ada Level II atau III untuk kandidat-kandidat ini.
- **Bentuk loot yang disarankan:** Enchanted Book, bukan armor yang sudah ter-enchant.
- **Usulan loot table (belum ACC final, kecuali Magnetism):**
  - **Echolocator:** Ancient City chest — cocok dengan tema deteksi dan eksplorasi berisiko.
  - **Glowcap:** Mineshaft chest dan Dungeon chest — utilitas eksplorasi yang dapat ditemukan lebih awal.
  - **Magnetism — ACC final:** Enchanted Book Magnetism I pada Trial Chambers Corridor Chest dan Supply Chest dengan peluang kecil; tidak masuk Ominous Vault.
  - **Tardigrade Rest:** belum ditentukan sampai konsep mekaniknya dirancang ulang.
- **Status distribusi:** Loot table Magnetism telah mendapat ACC. Lokasi lain masih berupa rekomendasi. Peluang drop numerik dan keseimbangan keseluruhan loot masih perlu ditetapkan.

## Ringkasan status kandidat armor

| Kandidat (nama kerja) | Target | Arah yang sudah dicatat | Bagian terbuka |
|---|---|---|---|
| Echolocator | Semua helmet | Radar entitas 3D radius 30 blok dengan kategori warna, arah relatif, grouping, dan prioritas performa | Detail teknis dan QA |
| Glowcap | Helmet | **ACC final:** toggle manual, ambient light 0–7, dynamic light level 14, biaya 1 Leyline XP/2 menit saat efek aktif, berhenti sementara di area terang atau saat XP habis | Detail teknis implementasi dan QA |
| Magnetism | Leggings | **ACC desain:** item pickup dan XP attraction +1,5 blok dari vanilla; Enchanted Book Level I di Trial Chambers Corridor Chest dan Supply Chest (peluang kecil), tidak di Ominous Vault | Nama dan aturan identifikasi item yang eligible |
| Tardigrade Rest | Chestplate | Kandidat perlindungan lingkungan; konsep lama dapat dirombak | Nama dan konsep mekanik baru |

**Batas persetujuan:** Glowcap telah mendapat ACC desain final sebagaimana ditulis pada bagian 52. Echolocator memiliki arah desain terperinci tetapi masih menunggu ACC final. Magnetism telah mendapat ACC untuk bonus jangkauan pickup dan distribusi loot; nama serta aturan identifikasi item yang eligible masih terbuka. Tardigrade Rest masih merupakan konsep kerja dengan keputusan penting yang terbuka. Tidak satu pun dari empat kandidat ini mendapat izin coding hanya karena desainnya disetujui atau dicatat di dokumen.


---

# J. Keputusan Desain 2.9.0 — Pembaruan Terbaru

> Bagian ini mencatat keputusan terbaru Usuup dan **menggantikan catatan lama yang bertentangan** pada bagian sebelumnya. ACC desain tetap bukan izin coding.

## 55. Magnetism — Dialihkan menjadi Talent

- **Status:** Arah desain Talent telah disetujui Usuup. Magnetism bukan lagi enchantment leggings.
- **Proses memperoleh Talent:**
  1. Pemain menemukan dua komponen custom yang berbeda di Trial Chambers.
  2. Kedua komponen memiliki identitas warna berbeda: satu merah dan satu biru.
  3. Kedua komponen digabungkan melalui crafting untuk menghasilkan item Magnet.
  4. Item Magnet digunakan sebagai syarat untuk membuka Talent Magnetism dengan mengklik node terkait pada Advancement.
- **Acuan visual ACC:** Item hasil crafting berbentuk magnet U dengan bagian merah dan biru yang sama-sama terlihat jelas. Kedua warna harus tetap dipertahankan pada tekstur item hasil crafting; jangan mengubahnya menjadi satu warna.
- **Komponen:** Nama kerja visual adalah Red Axis dan Blue Axis. Nama final item/komponen belum dikunci.
- **Efek Talent yang dipertahankan dari konsep sebelumnya:** Jangkauan pickup item bertambah 1,5 blok dari vanilla dan jangkauan tarikan XP orb bertambah 1,5 blok dari vanilla.
- **Pengecualian pickup:** Item yang sengaja dijatuhkan pemain sendiri, misalnya untuk membuang atau menyortir inventory, tidak boleh ditarik oleh Magnetism.
- **Loot Trial Chambers:** Usulan lama Enchanted Book Magnetism I pada Corridor Chest dan Supply Chest, serta pengecualian Ominous Vault, telah **digantikan** oleh dua komponen custom. Penempatan loot dan peluang kemunculan kedua komponen masih perlu ditentukan.
- **Belum diputuskan:** Nama final kedua komponen, resep crafting, loot chest spesifik dan peluangnya, serta detail penggunaan item Magnet saat klik node Advancement.
- **Catatan status:** Talent dan visual crafting telah mendapat ACC desain. Detail yang belum diputuskan tidak boleh diasumsikan final.

## 56. Echolocator — ACC desain final

- **Target:** Semua jenis helmet.
- **Status:** Desain radar entitas pada bagian I.51 telah mendapat ACC final dari Usuup.
- **Spesifikasi desain:** Tetap mengikuti seluruh perilaku yang dicatat pada bagian I.51: radius bola 3D 30 blok, deteksi mob dan pemain lain menembus blok, kategori warna, indikator arah relatif terhadap kamera termasuk komponen vertikal, tanpa jarak/nama/identitas spesifik, serta pengelompokan entitas sejenis dalam jarak maksimum 2 blok.
- **Performa:** Tetap mengikuti arah optimasi pada bagian I.51; tidak melakukan pemindaian ulang dunia pada setiap frame render.
- **Terbuka untuk verifikasi implementasi:** Interval cache/update, klasifikasi entitas modded, multiplayer, serta perlakuan entitas invisible/spectator. Hal teknis ini tidak membatalkan ACC desain.
- **Batas persetujuan:** ACC desain, belum ACC coding.

## 57. Bastion — Pengganti nama Tardigrade Rest

- **Nama:** Bastion — telah mendapat ACC dari Usuup.
- **Target:** Chestplate.
- **Level maksimum:** I.
- **Ambang aktivasi:** Bastion aktif jika damage setelah mitigasi vanilla **lebih dari 5 HP**. Damage 5 HP atau kurang tidak memicu efek.
- **Urutan perhitungan:** Damage yang diperiksa Bastion adalah damage setelah mitigasi vanilla, tetapi sebelum Absorption menyerap damage. Dengan demikian, damage yang nantinya ditangani oleh Absorption tetap menjadi dasar perhitungan Bastion.
- **Reduksi:** Mengurangi 50% dari damage yang menjadi dasar perhitungan Bastion.
- **Healing:** Sebanyak 50% dari damage yang berhasil dicegah dikonversi menjadi heal, dibulatkan ke atas.
- **Rumus:** `heal = ceil(damage_dicegah × 0.5)`, dengan `damage_dicegah = damage_dasar × 0.5`. Secara ekuivalen, nilai heal sebelum dibatasi oleh HP yang hilang adalah `ceil(damage_dasar × 0.25)`.
- **Contoh:** Damage dasar 10 HP menghasilkan reduksi 5 HP dan heal 3 HP (`ceil(5 × 0.5) = 3`). Pemain menerima 5 HP damage.
- **Damage berulang/DoT:** Setiap damage event dihitung secara independen. Damage per tick dari lava, api, atau Wither yang berada pada atau di bawah ambang tidak memicu Bastion; tidak diperlukan pengecualian DoT khusus.
- **Damage bypass armor:** Tetap dapat memicu Bastion jika damage yang diperiksa setelah mitigasi vanilla lebih dari 5 HP.
- **Batas heal:** Tidak ada batas heal tambahan per aktivasi. Healing tetap dibatasi oleh jumlah HP yang hilang agar tidak melebihi maximum health normal.
- **Saat HP penuh:** Bastion tetap mengurangi damage; healing yang tidak dapat dipakai karena HP penuh akan hilang.
- **Cooldown:** Tidak ada cooldown. Setiap serangan/damage event yang memenuhi syarat diproses secara independen.
- **Efek samping healing:** Healing Bastion hanya memulihkan HP dan tidak memicu efek lain yang bereaksi terhadap healing; tidak boleh memicu Bastion sendiri.
- **Performa:** Pemrosesan dilakukan saat damage event, bukan melalui polling setiap tick atau pemeriksaan kontinu. Hindari pekerjaan tambahan yang tidak diperlukan pada client maupun server.
- **Status:** Nama dan mekanik utama telah mendapat ACC. Detail teknis implementasi dan pengujian tetap diperlukan; ACC desain bukan ACC coding.
 


## 58. Magnetism — Spesifikasi final komponen dan crafting

- **Status:** Desain Magnetism telah mendapat ACC final dari Usuup. Bagian ini menggantikan detail komponen, resep, loot, dan aturan pickup yang masih terbuka pada bagian J.55.
- **Bentuk Talent:** Magnetism tetap merupakan Talent, bukan enchantment leggings. Magnet dibuat dari dua komponen yang ditemukan di Trial Chambers, lalu digunakan untuk membuka node Magnetism pada Advancement. Setelah Talent terbuka, Magnet tetap berada di inventory dan tidak dikonsumsi.
- **Efek Talent:** Jangkauan pickup item bertambah 1,5 blok dari vanilla dan jangkauan tarikan XP orb bertambah 1,5 blok dari vanilla.
- **Aktivasi:** Talent aktif selama item Magnet berada di inventory pemain.
- **Lima item terkait:**
  - Crimson Crystal — placeholder bahan kristal merah.
  - Azure Crystal — placeholder bahan kristal biru.
  - Crimson Pole — komponen merah yang masuk loot table.
  - Azure Pole — komponen biru yang masuk loot table.
  - Magnet — item hasil crafting yang digunakan untuk membuka Talent.
- **Resep Crystal menjadi Pole:** Susunan vertikal pada satu kolom crafting grid: Iron Ingot di slot atas, Crystal yang sesuai di slot tengah, dan Iron Ingot di slot bawah. Crimson Crystal menghasilkan Crimson Pole; Azure Crystal menghasilkan Azure Pole. Resep ini berlaku sekarang untuk 2.9.0; tidak perlu menunggu update ore.
- **Loot Trial Chambers:** Crimson Pole dan Azure Pole masing-masing memiliki peluang 30% pada loot roll yang sesuai di semua jenis chest, Vault biasa, dan Ominous Vault. Crystal tidak dimasukkan ke loot table.
- **Resep Pole menjadi Magnet:** Kedua Pole digabungkan melalui crafting untuk menghasilkan Magnet. Detail susunan grid untuk resep ini belum ditetapkan dalam keputusan ini.
- **Pengecualian pickup:** Item yang sengaja dijatuhkan secara manual oleh pemain (misalnya membuang atau menyortir inventory) diberi penanda khusus dan diabaikan oleh Magnetism. Item dari mob drop, mining, chest, dan aktivitas dunia lainnya tetap dapat ditarik. Item yang jatuh akibat kematian pemain tetap dapat ditarik.
- **Performa:** Penanda item manual ditetapkan ketika item entity dibuat; Magnetism tidak perlu melakukan scan berulang setiap tick untuk menebak asal item.
- **Status:** Desain final ACC. Implementasi dan QA teknis tetap terpisah; ACC desain bukan izin coding.

## 59. ArcaneVault 2.9.0 — Implementasi dan QA teknis

- **Status:** Implementasi 2.9.0 selesai; AV-Build Build #954 SUCCESS dan GameTest #800 SUCCESS (**205/205 required tests passed**).
- **Source code/test snapshot:** `c52086d439fcd7b0d7fa3ddb24aac9cc13174d3a`.
- **AV-Build mirror:** `4dda47dfb4c80d1594e5bc009b26e1dcb940ba7d`; `UPSTREAM_SOURCE_COMMIT` mengunci snapshot source di atas.
- **Glowcap I:** Enchantment helmet dengan toggle. Dynamic light level 14 hanya aktif saat ambient light 0–7; mengonsumsi 1 Leyline XP setiap 120 detik ketika berada dalam kondisi gelap. Biaya dan cahaya berhenti di area terang, saat toggle OFF, atau saat saldo tidak cukup.
- **Echolocator I:** Enchantment helmet dengan radar 3D radius 30 blok. Hostile merah, neutral kuning, passive hijau, dan player biru; entity sejenis dalam jarak 2 blok dapat dikelompokkan. Neutral yang menjadi agresif ditampilkan merah.
- **Bastion I:** Enchantment chestplate. Damage setelah mitigasi vanilla yang lebih besar dari 5 HP dikurangi 50%; setengah damage yang dicegah dikonversi menjadi healing dan dibulatkan ke atas. Tidak memakai cooldown.
- **Magnetism:** Tetap Talent, bukan enchantment. Crimson Crystal dan Azure Crystal adalah bahan crafting; keduanya tidak masuk loot table. Crimson Pole dan Azure Pole masing-masing memiliki peluang drop 30% pada loot roll Trial Chambers chest, Vault, dan Ominous Vault. Setiap Pole dibuat secara vertikal dari Iron Ingot–Crystal–Iron Ingot. Magnet dibuat dari kedua Pole; susunan horizontal Crimson Pole di kiri dan Azure Pole di kanan dipilih sebagai detail implementasi karena susunan grid belum ditentukan pada keputusan J.58. Magnet tidak dikonsumsi saat unlock dan harus tetap ada di inventory agar Talent aktif. Pickup item dan XP orb bertambah 1,5 blok; manual player drops diabaikan, sedangkan item yang jatuh karena kematian tetap dapat ditarik.
- **Profil build:** `release` memakai peluang drop Pole 0.30; `test-100` memakai 1.00 untuk pengujian. Profil test tidak boleh dipakai sebagai release.
- **Artefak release:** `arcane-vault-2.9.0.jar`, 1,565,550 bytes; SHA-256 `7e2d432e303bda9345766e102217d08eb75b9a8edae0621edfbc9672c461415f`.
- **Artefak test-100:** `arcane-vault-2.9.0.jar`, 1,565,519 bytes; SHA-256 `592137972ae040091ec04fb1fe0b88ee591ff745574cf9244bba829c02e4f69d`.
- **Preservasi:** `oathkeeper_arena.nbt`, layout Soul Lantern, dan `CustomAnvilTransaction.java` tidak diubah. Class transaksi tersebut tetap source-only dan tidak masuk JAR/mirror publik. Workflow GitHub Actions tetap hanya berada di AV-Build.
- **Batas bukti:** CI membuktikan kompilasi, validasi resource/profil, isi JAR, dan 205 GameTests. Manual client startup, multiplayer, dan playtest dunia live belum diklaim.

## Ringkasan status terbaru

| Kandidat | Target | Status terbaru |
|---|---|---|
| Glowcap | Helmet | Implemented 2.9.0; CI Build #954 dan GameTest #800 (205/205) |
| Magnetism | Talent | Implemented 2.9.0; Pole loot 30% release / 100% test-100; Magnet unlock; pickup +1,5 blok |
| Echolocator | Semua helmet | Implemented 2.9.0; CI GameTest #800 (205/205) |
| Bastion | Chestplate | Implemented 2.9.0; ambang >5 HP, reduksi 50%, heal ceil 50% damage dicegah |

**Pembaruan status dokumen:** Bagian I.53 dan loot table Magnetism lama harus dibaca sebagai catatan historis yang telah digantikan oleh bagian J.55. Bagian I.54/Tardigrade Rest telah diganti namanya menjadi Bastion; mekanik lamanya tidak berlaku dan digantikan oleh bagian J.57.


## 60. Ground Item Clumps — atomic pickup and label regression tests

- Built-in client label: only the exact crosshair-targeted ItemEntity with a clump total greater than its vanilla max stack size is eligible, within the normal 64-block name-tag range. Item-name segment is white (ChatFormatting.WHITE, 0xFFFFFF); quantity segment is gold (ChatFormatting.GOLD, 0xFFAA00). Never mutate ItemEntity.customName; an existing custom name remains vanilla-owned.
- Merge eligibility requires getMaxStackSize() > 1 on both stacks and ItemStack.isSameItemSameComponents(a, b). Identical swords/tools/armor/potions/enchantment books/Shulker Boxes with max stack size one are never merged.
- Player pickup calculates vanilla visible count plus the extra attachment before modifying/discarding. Only successfully inserted items are removed from the total. Any positive remainder stays in the entity with a visible count between 1 and max stack size; a full inventory leaves the total unchanged.
- Hopper extraction follows the same accepted-count accounting. A partially or fully inserted visible stack cannot silently discard an attachment remainder.
- ItemEntity portal/dimension replacement copies the extra clump total to the destination entity.
- Required automated coverage: color/target/range/customName; identical sword separation and pickup; 300 with 40 free spaces leaves 260; full inventory preserves 300; Hopper pickup from 200 preserves the remainder; two-player pickup isolation.
- Automated GameTests do not replace manual checks for portal transitions, mod compatibility, and live multiplayer.


## 61. Ground Item Clumps — client sync and named loot labels

- Server S2C total payload is sent after `EntityTrackingEvents.START_TRACKING` and after every authoritative clump total change. The client cache is keyed by entity ID and cleared on entity unload/disconnect.
- Built-in labels apply to every nearby ItemEntity, including count 1 and ordinary stack-sized drops. Use the persistent Ground Item Clumps total when present; otherwise use `ItemStack.getCount()`.
- For every candidate within 8.0 blocks, raycast from `player.getEyePosition(partialTick)` to `item.position().add(0, item.getBbHeight() * 0.5, 0)` with `ClipContext.Block.OUTLINE` and `ClipContext.Fluid.NONE`. Player facing direction is irrelevant. A block hit before the item suppresses that candidate; all unobstructed candidates are rendered.
- Render a separate billboard with full-bright packed light `LightCoordsUtil.FULL_BRIGHT` (`0x00F000F0` in Minecraft 26.3), opaque white name `0xFFFFFFFF`, opaque gold suffix `0xFFFFAA00`, and the vanilla translucent black nametag background. Never mutate `ItemEntity.customName`.
- Hoardhold retains one Utility Talent node with seven explicit right-click levels, per-player persistent attachments, two exact item/component drawers, level-dependent capacity, refill after inventory space opens, keep-inventory death behavior, and a scrollable lower-right Left Ctrl requirements panel.
- Hoardhold drawer admission is restricted to tagged stackable raw material outputs from Harvester, SMS, Timber, Veinminer, and Broadwork. FOOD/CONSUMABLE items and non-stackable items are rejected at both pickup and storage boundaries.
- Required GameTests: vanilla count-1 and normal-stack labels, clump total labels, all visible candidates despite player facing away, wall occlusion, 8-block limit, ARGB alpha/full-bright constants, customName preservation, Hoardhold seven-level click progression/capacity, raw-vs-Silk-Touch component identity, valid inventory counts, refill, death drops, UUID isolation, and Left Ctrl X/N panel formatting.
- Automated GameTests do not replace manual client rendering, varied wall-shape occlusion, or live multiplayer packet verification.


## 62. Ground Item Clumps — 64-block named-loot range and full-bright text

- Client detection covers every ItemEntity whose eye-to-center distance is **<=64.0 blocks**. A target just beyond 64.0 is excluded. Player crosshair direction is irrelevant.
- Each target remains gated by a direct `ClipContext.Block.OUTLINE` / `ClipContext.Fluid.NONE` raycast from the player's interpolated eye position to the ItemEntity center. Any solid-block hit at or before the target suppresses its label.
- Vanilla `EntityTypes.ITEM.clientTrackingRange()` is six chunks (96 blocks), so it exceeds the 64-block label radius. Initial clump totals continue to arrive on START_TRACKING and every authoritative total change continues to update the client cache.
- The renderer uses `Font.DisplayMode.SEE_THROUGH`, `LightCoordsUtil.FULL_BRIGHT`, opaque white/gold styled text, and a separate translucent black text background. It does not modify `ItemEntity.customName`.
- Required GameTests: visible ItemEntity at exactly 64.0 blocks; reject just beyond 64.0; preserve tracking-range coverage; retain solid-block occlusion; verify ARGB alpha, full-bright packed light, background alpha, and customName preservation.
- Final AV-Build Build #1199 and GameTests #1045 passed for release and test-100; both GameTest profiles passed 269/269 required tests.
- Automated tests do not replace manual client startup, visual rendering, or live multiplayer verification.


## Sanctuary — dynamic crying-obsidian template

- Sanctuary uses only `arcanevault:sanctuary`, authored at `src/main/resources/data/arcanevault/structure/sanctuary.nbt`. The required marker is a `minecraft:crying_obsidian` block; code discovers its local X/Y/Z dynamically by selecting the marker nearest the structure template's geometric center. There is no fixed local-Y assumption.
- The anchor is positioned at least 1,000 horizontal blocks from world spawn. Preserve the established 500-block minimum clearance from living players, world border/build-height checks, and lazy non-forcing chunk loading with a 512-block trigger.
- Generation waits until all chunks covering the complete template are naturally loaded, then preflights every authored block position before placing any part. Any collision with non-replaceable blocks, fluids, block entities, ores, or existing structures rejects the complete candidate; no partial Sanctuary is placed.
- Placement never overwrites existing blocks. Template entity records are not spawned by the Sanctuary placement pipeline; in particular it does not create or replace a sword display above the crying-obsidian marker.
- The saved marker position is the only Oathkeeper Gate activation point. Stage 3 UUID/quest checks, confirmation, and Void Arena teleport remain owned by `OathkeeperStage3Service`.
- The legacy `oathkeeper_arena.nbt` remains unchanged and is used by `VoidArenaService` only. It must never be used as a Sanctuary fallback.
- Required GameTests: dynamic marker selection at non-fixed Y; 999/1,000-block spawn boundary; 512-block generation trigger; full-site preflight rejection on one unsafe block/fluid; preservation of ores/structures; saved marker and chunk-progress state; only registered crying obsidian activates; no generated sword display.
- The new Sanctuary NBT was not supplied with this change. Build/GameTests validate the code path and safety helpers; in-world structure generation remains unavailable until `sanctuary.nbt` is added at the exact path above.


## 63. ArcaneVault 3.0.0-A90 — UnboundDungeon fixed Checking release

- Entry Checking deadline is exactly 600 Dungeon ticks. At 599 ticks the player remains Checking; on tick 600 the player is released even when a room builder is still active.
- The player may move throughout the protected 3×3 arrival footprint. Only movement outside the footprint is clamped back to its center.
- Entry no longer waits for generation readiness or calls the destructive initial-spawn audit. Existing spawn-room container contents remain intact.
- Background room generation continues independently after release; no second reset is started and no player re-lock occurs.
- Automated coverage: `dungeonCheckingReleasesAtExactly600TicksWithoutWaitingForBackgroundWork` and `dungeonCheckingAllowsMovementInsideThreeByThreeAreaAndClampsOnlyOutside`.
- Manual visual and multiplayer verification remain separate from GameTest/CI results.


## 64. ArcaneVault 3.0.0-A91 — UnboundDungeon Safe Spawn relocation

- Managed Dungeon mobs inside the 24-block permanent-spawn or player safety radius are relocated to valid loaded rooms with safe footing, two-block clearance, current session stamps, local room capacity, and player separation.
- Mobs retain their original entity identity, managed tag, persistence, and tracked-registry membership. A missing safe destination causes a retry, not deletion.
- The initial spawn audit is non-destructive: it does not discard dropped items or clear any container/loot.
- Automated coverage: `dungeonSafeZoneRelocatesManagedMobsWithoutDiscardingThem` and `dungeonSafeZoneAuditPreservesContainersAndRelocatesTaggedMobs`.


## 65. ArcaneVault 3.0.0-A92 — UnboundDungeon mob distance cleanup

- A managed hostile mob is retained when at least one living active player in the same Dungeon is within or exactly 100 blocks.
- It is discarded and untracked only when every active player is strictly farther than 100 blocks. The check runs before the narrower AI-maintenance relevance filter.
- Automated coverage: `dungeonMobDistanceCleanupKeepsMobsNearAnyActivePlayerAndRemovesBeyond100`.


## 66. ArcaneVault 3.0.0-A93 — UnboundDungeon mob multiplexing

- Each base spawn rolls 0–2 extra copies of the same species. Every copy receives an independent progression/equipment roll and managed-Dungeon identity.
- Copies obey local room, global dynamic, and per-tick spawn caps. Each entity owns its own one-time Depth reward claim.
- Automated coverage: `dungeonMobMultiplexingCreatesIndependentCopiesWithinAllCaps`.


## 67. ArcaneVault 3.0.0-A94 — UnboundDungeon exit cleanup optimization

- Cleanup is bounded to 8,192 block positions and 128 entity removals per server tick.
- No chunks are force-loaded. Naturally unloaded room cells remain marked stale for lazy cleanup/regeneration when naturally loaded.
- Loaded chunks must pass block/container clearing, full positional verification, full-column non-player entity cleanup, and final entity verification before completion.
- A cell stamp is removed only when every chunk task covering the cell has completed.
- Automated coverage: `dungeonResetDoesNotCountAnUnloadedChunkAsCleared` and the existing full-column entity/container reset tests.


## 68. ArcaneVault 3.0.0-A95 — UnboundDungeon minimalist HUD

- One dedicated top-left HUD replaces the progression Boss Bar entirely.
- It displays Depth, Depth Points, Exploration Distance, and Checking/Exploring/Cleanup status. Cleanup includes processed/total loaded chunks.
- The same per-player server-authoritative payload is used for all states; multiplayer values are not shared or substituted.
- Automated coverage: `dungeonDepthMarketplaceHookAndPersonalHudRefresh`, `dungeonHudUsesTheApprovedDepthAndExplorationLabels`, and `dungeonDepthAndHudRemainIsolatedBetweenPlayers`.


## 69. ArcaneVault 3.0.0-A96 — Quick Dungeon Depth command

- Admin/testing syntax: `/arcanevault dungeon depth add <player> <amount>`.
- Requires Game Master permission. The selected target must be alive and inside UnboundDungeon; amount is limited to 1–1,000,000.
- The command uses the existing per-player Depth progression method and refreshes the affected player's HUD only.
- Automated coverage: `dungeonDepthAdminCommandHasPermissionAndBoundedPlayerArguments`.


## 70. ArcaneVault 3.0.0-A97 — Recovery Chest presentation

- The Recovery Chest faces an open player-access side with clear standing space in front.
- One floating, non-blocking “Recovery Chest” label appears above it; the chest lid clearance remains open.
- Per-player recovery data is unchanged. Ender Chest integration remains pending the user's own NBT asset.
- Automated coverage: `dungeonRecoveryChestFacesOpenSpawnAreaAndHasNonBlockingLabel`.


### A97 GameTest correction note

- Entry Checking now remains active through the full 600-tick window and clamps only positions on/outside the 3×3 perimeter.
- Managed mob relocation and multiplexed copies use the room's actual floor level, allowing valid 1-floor rooms to supply safe spawn positions.


## 71. ArcaneVault 3.0.0-A99 — UnboundDungeon Boss Bar, safe-spawn evaluation, and NBT loot cleanup

- The Dungeon Boss Bar is server-owned and per player. It displays Depth, kill-earned Depth Points, and elapsed run time; it no longer shows Exploration Distance or block counts.
- The Lunge HUD remains independently visible; the legacy top-left Dungeon HUD is no longer registered.
- Checking permits movement throughout the complete 3×3 grid of authored 9×9 spawn rooms (27×27 horizontal footprint), not merely the center 3×3 blocks.
- Managed mobs receive a persistent safe-zone evaluation tag at first spawn/load. A mob initially outside all protected radii is never teleported merely because a player later approaches. Mobs initially inside the radius keep retrying relocation until a valid safe room is found.
- Runtime container loot replaces inherited structure-NBT inventory before approved rewards are populated. Ladder and Spruce Door item remnants are excluded from generated-room cleanup.
- Automated coverage: dungeonBossBarUsesDepthAndPointsWithoutDistance, dungeonDepthAwardsPointsFromKillsAndUsesApprovedCurve, dungeonCheckingAllowsMovementAcrossThreeByThreeSpawnRoomsAndClampsOnlyOutside, dungeonSafeZoneDoesNotRelocateMobsThatSpawnOutsideRadiusWhenPlayerApproaches, and dungeonContainerLootReplacesLegacyNbtLadderAndDoorItems.
- The exact time interval for escalating Dungeon difficulty is intentionally not guessed; it remains pending user approval.
- Manual client Boss Bar/Lunge coexistence and live mob behavior remain separate from automated GameTest results.


## 72. ArcaneVault 3.0.0-A100 — UnboundDungeon endless time scaling, Traits, and nameplates

- Difficulty Stage 1 covers the first ten minutes. Every completed ten-minute interval advances the stage and adds +2 to the encounter level used for newly spawned mobs, on top of the nearby player's Depth. The bonus resets with the player's Dungeon run; the Boss Bar shows the current stage.
- Mob level has no gameplay cap. Rarity probability uses the last approved endgame weight row after its final band; Minecraft attributes remain clamped to safe numeric values.
- Mythic mobs gain one additional Trait instance per 50 levels. Trait rolls use replacement, duplicates are stored as stack counts, and stack counts affect the relevant trait effect, variant name, tooltip, and Depth reward.
- Dungeon mob labels use a custom client renderer: 64-block maximum range, OUTLINE/NONE line-of-sight raycast, full-bright billboard text, and translucent dark background. Vanilla name rendering is disabled to prevent duplicate labels.
- Automated coverage: ten-minute stage boundaries, unbounded depth-to-mob-level conversion, repeated Mythic Trait allocation, and nameplate metadata. Manual client rendering and wall-shape checks remain separate.


## 3.0.0-A101
- Boss Bar shortened to Depth / Depth Points / Time.
- Vanilla targeted nameplate disabled for managed Dungeon mobs; custom labels are cached and limited to 12 nearest mobs within 48 blocks, refreshed every four client ticks.
- Room mob spawning is paused while any player remains in Checking Dungeon.
- Managed mobs entering the permanent 24-block spawn safe radius are removed.
- Incoming armor damage penalty and Equipment Check restriction message removed; offensive weapon scaling remains unchanged.
- Mob spawn budget reduced to two per tick.
- Safe Room bounds are not present in the current source and remain pending an authored region.


## 3.0.0-A102 — UnboundDungeon corrections
- Boss Bar label is exactly `Depth`, `Depth Points`, and `Time`; no Dungeon name or Difficulty label.
- Custom mob labels use depth-tested text and the vanilla targeted label is suppressed at EntityRenderer level.
- Spawn Safe Room purge covers managed and unmanaged mobs across the full permanent 24-block radius.
- Room mob spawn has a final Checking-state guard.
- Equipment Check reports weapon/offensive scaling only; armor and defensive enchantments remain vanilla.
