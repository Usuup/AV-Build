> **Status notice — 14 December 2026:** The Oathstrike material below is a historical concept snapshot and is superseded for Levels 1–5 by [`docs/OATHSTRIKE_LEVELS_1_5_IMPLEMENTATION.md`](docs/OATHSTRIKE_LEVELS_1_5_IMPLEMENTATION.md). Use that document for the current approved mechanics, Level X maximum, and forging cost decisions.

# ArcaneVault — Idea Register

Dokumen ini adalah **pusat seluruh rancangan enchantment ArcaneVault**. Gunakan file ini sebagai satu-satunya sumber utama untuk ide dan keputusan desain agar tidak ada spesifikasi yang tersebar atau saling berbeda.

> **Status umum:** Thermal Glide dan Tailwind sudah memiliki prototype implementasi data + gameplay pada branch `feature/elytra-enchantments`. Quarry memiliki prototype gameplay awal pada branch `feature/quarry-momentum-26.3`; build dan pengujian runtime dicatat terpisah. Gambler dan Oathstrike belum diimplementasikan.
> **Target desain:** Minecraft Java 26.3 · Java 25 · Fabric · Mojang Official Mappings

## Daftar Enchantment

| Enchantment | Fokus | Status desain |
|---|---|---|
| **Gambler** | Perbaikan atau pengurangan durability dengan sistem risiko | **Mekanisme dan maksimum Level III disepakati (ACC Grand Leader atas delegasi Usuup)** — parameter trigger/pity pasca-LOSE masih terbuka |
| **Oathstrike** | Combat enchantment Sword dengan warisan kesatria, forging, quest paralel, boss, dan level progression | **Desain lengkap mendapat ACC Usuup pada 03-12-2026; belum ACC coding** |
| **Quarry** | Enchantment pasif pendamping Efficiency; progressive mining speed dan visual progress pada tool | **Gameplay prototype + rebalance pada `testing/quarry-rng100`** — progress, decay, HUD, dan penguatan bertingkat sudah dikodekan; runtime balancing menunggu tes in-game |
| **Thermal Glide** | Elytra; memanfaatkan panas untuk membantu daya angkat saat gliding | **Mekanik Level I dipilih dan diimplementasikan pada feature branch** — runtime/loot/Penchant masih menunggu pengujian game |
| **Tailwind** | Elytra; mendapat dorongan saat arah gerak horizontal sejalan dengan arah pandang horizontal pemain | **Revisi aktivasi disetujui dan ditetapkan Grand Leader atas delegasi Usuup** — implementasi dan runtime retest menyusul |


## Referensi Filosofi Desain — Variasi Mekanik

> **Status: referensi inspirasi, bukan spesifikasi mekanik yang mengikat.** Tabel ini membantu menjaga agar enchantment ArcaneVault memiliki identitas dan pola aktivasi yang beragam. Detail setiap enchantment tetap mengikuti bagian desain masing-masing dan keputusan ACC terbaru.

| Enchantment | Pola mekanik | Identitas desain |
|---|---|---|
| **Thermal Glide** | Kondisional — lingkungan | Efek muncul ketika pemain memenuhi kondisi lingkungan panas saat gliding |
| **Tailwind** | Kondisional — gerakan | Efek bergantung pada arah dan kondisi gerak pemain |
| **Quarry** | Progresif — aktivitas | Kekuatan tumbuh melalui aktivitas mining dan akumulasi stack |
| **Oathstrike** | Proc tunggal — combat; progression quest — akuisisi/leveling | Satu roll peluang pada hit valid; dibangkitkan melalui warisan kesatria, quest paralel, boss, dan forging; leveling bukan Penchant |
| **Gambler** | RNG bertingkat — risiko/hadiah | Satu-satunya enchantment yang dirancang memakai rangkaian undian kompleks seperti activation, tier, dan WIN/LOSE |

**Prinsip desain:** jangan menambahkan RNG berlapis ke setiap enchantment hanya agar efeknya terasa acak. Utamakan kondisi lingkungan, gerakan, progres aktivitas, atau pemicu langsung bila itu lebih sesuai dengan identitas enchantment. Gambler menjadi pengecualian yang memang berfokus pada risiko dan hadiah.

Tabel ini adalah alat bantu inspirasi. Ia tidak mengubah, mengunci, atau menggantikan spesifikasi dan balancing tiap enchantment. Oathstrike menggunakan satu roll proc sederhana pada combat; jalur penempaan dan quest merupakan sistem progres tersendiri, bukan RNG berlapis.

---

## Aturan Umum Dokumentasi

- Judul setiap rancangan memakai format: `[Minecraft Version] - [Idea Name] - [DD-MM-YYYY, HH:mm]`.
- Keputusan yang sudah disepakati ditulis sebagai aturan desain.
- Hal yang belum diputuskan harus tetap ditandai sebagai **belum diputuskan**. Jangan menganggapnya sebagai izin untuk memilih sendiri ketika implementasi.
- Sebelum coding, verifikasi API dan event terhadap Minecraft 26.3 serta Mojang Official Mappings.
- `ArcaneVault_idea.md` adalah register utama untuk enchantment yang telah dipilih/ACC.
- Kandidat yang belum mendapat ACC disimpan di `ArcaneVault-testing.md`; jangan memindahkannya ke register utama sebelum Usuup menyetujui konsepnya.
- Perubahan desain pada enchantment utama diperbarui di file ini.

---

# 26.3 - Gambler - [01-12-2026, 17:01]

> **Status:** Mekanisme inti Gambler tetap menjadi acuan. Maksimum Level III dan pengaruh level terhadap peluang aktivasi dasar telah mendapat ACC dari Grand Leader atas delegasi eksplisit Usuup. Level hanya meningkatkan frekuensi aktivasi secara terbatas; distribusi tier, peluang WIN/LOSE, dan besar efek tidak meningkat. Parameter teknis yang belum diputuskan tetap ditandai terbuka.

## 1. Konsep

Gambler adalah enchantment durability dengan sistem risiko dan hadiah. Ketika peluang aktivasi berhasil, sistem menjalankan dua undian berurutan:

1. **Tier Draw** menentukan besar efek yang mungkin diterima.
2. **WIN / LOSE Draw** menentukan apakah item diperbaiki atau kehilangan durability.

Kondisi durability item memengaruhi peluang WIN/LOSE. Item yang lebih rusak mendapatkan peluang WIN lebih besar.

## 2. Aktivasi dan Pity

- Mekanik hanya bekerja pada item yang memiliki enchantment **Gambler**.
- Setiap item menyimpan pity/activation progress secara mandiri. Progress mengikuti item, bukan pemain atau slot inventory.
- Gambler memiliki **maksimum Level III**.
- Peluang aktivasi dasar mengikuti level enchantment:

| Level Gambler | Peluang aktivasi dasar |
|---|---:|
| **I** | **0,5%** |
| **II** | **0,75%** |
| **III** | **1,0%** |

- Peluang aktivasi dasar tersebut digunakan sebagai awal pity untuk level yang sedang dimiliki item.
- Setelah satu **activation roll gagal**, peluang aktivasi berikutnya menjadi dua kali lipat, dengan batas maksimum **100%**.
- Setiap item menyimpan pity/activation progress secara mandiri. Progress mengikuti item, bukan pemain atau slot inventory.
- Hasil **WIN** mereset pity item ke peluang aktivasi dasar sesuai level Gambler saat ini.
- Hasil **LOSE** bukan keberhasilan repair, sehingga tidak mereset pity. Aturan tepat untuk peluang aktivasi berikutnya setelah LOSE tetap perlu dikunci sebelum implementasi.
- Level hanya mengubah **peluang aktivasi dasar**. Level tidak mengubah distribusi Tier Draw, peluang WIN/LOSE, multiplier tier, rumus/besar repair, maupun besar pengurangan durability.
- Menaikkan level tidak boleh menghapus atau mengurangi pity progress yang sudah terkumpul pada item.
- **Unbreaking belum dipastikan menjadi syarat atau bonus Gambler.** Ketergantungan dan bonus Unbreaking dari mekanik lama tidak boleh otomatis dibawa ke rancangan baru.
- Trigger yang membuat Gambler melakukan percobaan pada tool dan armor masih perlu dikunci.

## 3. Tier Draw

Setelah aktivasi berhasil, sistem mengundi satu tier dengan distribusi berikut:

| Tier | Peluang | Multiplier efek |
|---|---:|---:|
| Common | **60%** | ×0,50 |
| Uncommon | **25%** | ×0,75 |
| Rare | **10%** | ×1,00 |
| Epic | **4%** | ×1,25 |
| Legendary | **1%** | ×1,50 |
| **Total** | **100%** | |

Distribusi ini merupakan versi nerf yang disepakati: Common lebih sering muncul, sedangkan tier tinggi lebih langka dan multiplier efeknya lebih rendah.

## 4. WIN / LOSE Draw

Setelah tier dipilih, sistem langsung melakukan undian WIN/LOSE secara terpisah.

| Durability item sebelum undian | Peluang WIN | Peluang LOSE |
|---|---:|---:|
| **50% atau lebih** dari durability maksimum | **50%** | **50%** |
| **Di bawah 50%** dari durability maksimum | **75%** | **25%** |

Aturan:
- Persentase durability dihitung dari kondisi item tepat sebelum undian WIN/LOSE.
- Batas 50% bersifat ketat: tepat 50% tetap memakai peluang 50/50. Bonus 75/25 hanya berlaku ketika durability kurang dari 50%.
- Bonus peluang item rusak berlaku untuk seluruh tier. Bonus ini hanya mengubah peluang WIN/LOSE, bukan distribusi tier.
- Peluang tetap 75/25 walaupun item hampir hancur; tidak ada peningkatan peluang tambahan di bawah ambang tersebut.

## 5. Efek dan Keamanan Durability

- **WIN:** memperbaiki item berdasarkan multiplier tier yang terpilih.
- **LOSE:** mengurangi durability item berdasarkan multiplier tier yang sama.
- Besar efek WIN dan LOSE menggunakan skala tier yang sama. Tier lebih tinggi berarti potensi hadiah dan kerugian lebih besar.
- **Gambler tidak boleh menghancurkan item melalui efek LOSE.** Durability tersisa harus memiliki batas minimum **1**.
- Jika pengurangan yang dihitung akan membuat durability kurang dari 1, pengurangan dibatasi agar item tepat menyisakan 1 durability.
- WIN tidak boleh memperbaiki item melebihi durability maksimum.

### Baseline Perhitungan Efek

Desain repair sebelumnya menggunakan rumus dasar:

`B = 5 + (0.01 × maximumDurability)`

Multiplier tier di atas direncanakan untuk mengalikan nilai dasar tersebut. Apakah rumus lama dipertahankan dan bagaimana pembulatan hasil akhirnya masih perlu dipastikan. Bonus multiplier repair lama dari Unbreaking tidak termasuk dalam rancangan Gambler baru.

Contoh jika nilai dasar hasil perhitungan adalah 20:

| Tier | Repair saat WIN | Pengurangan durability saat LOSE* |
|---|---:|---:|
| Common | 10 | 10 |
| Uncommon | 15 | 15 |
| Rare | 20 | 20 |
| Epic | 25 | 25 |
| Legendary | 30 | 30 |

`*Pengurangan LOSE tetap dibatasi agar item menyisakan minimal 1 durability.`

## 6. Feedback dan Tooltip

- Sound: **ON** secara default.
- Particle: **ON** secara default.
- Action Bar: **OFF** secara default.
- Dalam satu event Gambler, sound dan particle ditampilkan **satu kali per pemain**, bukan satu kali untuk setiap item yang terkena event.
- Pengaturan feedback tetap dapat dikonfigurasi.
- Tooltip menampilkan peluang aktivasi/pity item saat ini.
- Apakah tooltip juga menampilkan peluang WIN/LOSE aktif atau peluang setiap tier masih menjadi keputusan UI yang perlu ditetapkan.

## 7. Alur Mekanik

```text
Item dengan Gambler melakukan aksi yang memenuhi syarat
                         |
                         v
                 Activation / Pity Roll
                    /           \
                  Gagal        Berhasil
                   |              |
              Pity maju       Undi Tier
                                  |
                                  v
                         Periksa durability
                                  |
                       +----------+----------+
                       |                     |
                    >= 50%                 < 50%
                       |                     |
                 WIN 50% / LOSE 50%   WIN 75% / LOSE 25%
                       |                     |
                       +----------+----------+
                                  |
                           Terapkan efek tier
                             /         \
                           WIN         LOSE
                            |            |
                         Repair     Kurangi durability
                                     minimal sisa 1
                            \            /
                             Update pity / feedback
```

## 8. Catatan untuk Pencocokan Diskusi dan Implementasi

Catatan di bawah ini tidak membatalkan status bahwa mekanisme Gambler sudah disepakati. Cocokkan dengan keputusan dari diskusi sebelumnya sebelum implementasi; jangan mengubah aturan yang telah disepakati hanya karena detailnya belum tertulis lengkap di dokumen ini.

1. Trigger untuk tool dan armor harus mengikuti keputusan akhir dari diskusi Gambler, termasuk aturan jumlah percobaan pada armor.
2. Apakah rumus dasar efek lama dipertahankan dan bagaimana aturan pembulatannya.
3. Perkembangan pity yang tepat ketika aktivasi berhasil tetapi hasil undian kedua adalah LOSE.
4. Biaya progres Penchant (`progress_cost_factor`) untuk menaikkan Gambler dari Level I ke II dan Level II ke III; perlu dikalibrasi agar tidak terlalu cepat di early game.
5. Tampilan akhir tooltip untuk peluang tier, peluang aktivasi/pity, dan peluang WIN/LOSE.
6. Implementasi event/API Minecraft 26.3 yang tepat.
7. Pastikan perubahan durability internal dari efek Gambler tidak dihitung Penchant sebagai penggunaan item tambahan; satu aksi gameplay asli maksimal memberi satu progress credit.

---

# 26.3 - Oathstrike - [03-12-2026, 17:46]

> **Status ACC desain per 03-12-2026:** Rancangan Oathstrike telah disetujui mencakup Preservation/Penchant, First & Final Forging, Oathkeeper's Sigil, UUID conflict recovery, atribusi lima quest dan 10 Advancements, combat, level progression, serta proteksi Sword. **Belum ada ACC coding.** Detail encounter The Fallen Oathkeeper (arena, summon, atribut, serangan, dan pola pertarungan) tetap ditunda; audit API Minecraft 26.3 dan pemetaan nilai konfigurasi Penchant tetap menjadi pekerjaan teknis sebelum implementasi.

## 1. Identitas dan Konsep

**Oathstrike** adalah combat enchantment khusus Sword dengan tema sumpah dan warisan seorang kesatria terdahulu. Enchantment ini menggantikan critical hit vanilla dengan peluang serangan khusus dan hanya diperoleh melalui rangkaian forging serta quest ArcaneVault.

- Nama enchantment: **Oathstrike**.
- Maksimum: **Level V**.
- Target item combat: Sword.
- Target proc: hostile mobs.
- Jalur akuisisi: crafting/forging dan quest ArcaneVault saja; bukan loot book, Enchanting Table, Villager, Anvil book, atau Penchant.
- ID registry final Oathstrike belum ditetapkan; `arcanevault:strike` hanya referensi ID historis dan tidak boleh digunakan sebagai ID final tanpa keputusan migrasi.

## 2. Oathkeeper's Heirloom dan First Forging

Sword yang dapat memulai perjalanan Oathstrike adalah **Diamond Sword atau Netherite Sword**. Sword di bawah tier Diamond tidak memenuhi syarat.

**Oathkeeper's Heirloom** menggunakan **Echo Shard vanilla sebagai item fisiknya**. Tidak ada item registry, model, atau tekstur baru yang dibuat untuk peninggalan ini.

- Item hasil resep harus diberi identitas khusus ArcaneVault, nama tampilan **Oathkeeper's Heirloom**, dan tooltip berikut:
  "A remnant of an oath sworn long ago."
  "The legacy of a knight who once protected the realm."
  "Required for First Forging."
- Nama, tooltip, dan penanda data khusus harus ikut terbawa ketika item dipindahkan antar-inventory atau disimpan.
- Echo Shard biasa tidak boleh diterima sebagai pengganti. Validasi harus memakai penanda data khusus, bukan hanya nama atau tampilan item.
- Resep crafting 3×3 telah disetujui dengan susunan berikut: **Totem of Undying** di slot atas-tengah; **Shield biasa** di kiri-tengah dan kanan-tengah; **Echo Shard** di tengah; **Iron Block** di bawah-tengah; serta **4 Gold Ingots** pada keempat slot diagonal/sudut. Kedua Shield tidak membutuhkan Preservation.
- **Preservation** adalah enchantment khusus Shield dengan maksimum **Level III**. Setiap kali pemain berhasil memblokir serangan menggunakan Shield dengan Preservation, pemain memperoleh **Resistance** dan **Absorption**; level kedua efek mengikuti level Preservation (I, II, atau III).
- Setiap blokir serangan yang benar-benar berhasil memberikan **Resistance** dan **Absorption** selama **5 detik**. Durasi kedua efek tidak dijumlahkan atau ditumpuk. Jika blokir berhasil lagi ketika efek masih aktif, kedua timer diperbarui kembali menjadi 5 detik penuh; level efek tetap mengikuti level Preservation pada Shield yang memicu blokir dan tidak meningkat karena blokir berulang.
- Preservation tidak menurunkan efek Resistance/Absorption yang lebih kuat yang sudah aktif dari sumber lain.
- Jalur perolehan: Preservation menjadi pilihan **Common/default pada Penchant Table**. Pemain memasangnya mulai Level I lalu menaikkan ke Level II dan III melalui sistem progression Penchant dengan penggunaan Shield. Preservation tidak membutuhkan enchanted book loot khusus.
- **Progression Preservation memakai pengaturan default Penchant 0.6.2+mc26.3 apa adanya.** ArcaneVault tidak menambahkan custom `progress_cost_factor` atau rumus 1,25×. Keputusan ini bersifat sementara; Preservation dapat di-rework pada masa mendatang, jadi balancing khusus tidak menjadi pekerjaan sekarang.
- Proposal lama Shield yang dikelilingi delapan Iron Ingots untuk memperoleh Preservation I dibatalkan; jangan implementasikan resep tersebut.
- Resource data-driven yang ada saat ini masih merupakan placeholder Level I tanpa efek. Itu belum sesuai spesifikasi final Level I–III; resource perlu diperbarui saat implementasi Preservation mendapat ACC coding.

First Forging dilakukan melalui **GUI Anvil vanilla yang dimodifikasi secara khusus oleh ArcaneVault**.

- Input: Diamond Sword atau Netherite Sword yang memenuhi syarat dan belum pernah menjalani First Forging, ditambah Oathkeeper's Heirloom dengan penanda data ArcaneVault yang valid.
- Status Sword dan syarat forging diperiksa ulang di server ketika output benar-benar diambil; UUID identitas Sword baru dibuat pada commit transaksi, bukan saat preview.
- Biaya final First Forging: **200 level XP total**.
- Biaya 200 level adalah biaya tetap. Biaya tersebut **tidak ditambah** biaya enchantment vanilla, prior work penalty, atau biaya kombinasi Anvil lainnya.
- Enchantment yang sudah ada pada Sword harus tetap dipertahankan.
- Operasi khusus harus mengganti perhitungan biaya default untuk transaksi First Forging saja. Operasi Anvil biasa tetap mengikuti seluruh perilaku vanilla.
- Biaya 200 level melampaui batas biaya Anvil vanilla sebesar 39 level. Karena itu, transaksi First Forging harus memiliki jalur perhitungan, tampilan biaya, validasi, dan pembayaran server-authoritative yang mengizinkan biaya 200 level hanya untuk resep forging yang valid. Jangan mengubah batas global Anvil; operasi Anvil biasa tetap vanilla.
- Jika Sword, Heirloom, atau level XP pemain tidak memenuhi syarat, output tidak boleh diambil dan input maupun XP tidak boleh dikonsumsi.
- XP dan Heirloom hanya dikonsumsi ketika pemain benar-benar mengambil output. Pengambilan output menjadi transaksi server-authoritative dan atomik: validasi seluruh input dan XP, pembayaran tepat 200 level, konsumsi Heirloom, serta perubahan status/UUID pada Sword harus berhasil bersama dan hanya terjadi satu kali. Preview output tidak membayar XP, mengonsumsi bahan, atau membuat UUID Sword aktif.
- Dalam Creative, biaya XP mengikuti perilaku Anvil vanilla; syarat Sword, Heirloom, status belum pernah ditempa, dan validasi server tetap berlaku.
- First Forging mengubah status dan nama tampilan Sword menjadi **Oathbound Sword**; proses ini belum memberikan enchantment Oathstrike atau bonus combat.
- Tidak perlu membuat GUI forging baru atau menggunakan sistem menjatuhkan item ke atas Anvil. Sistem dropped-item Anvil yang pernah dibahas bukan rancangan aktif.


### Nama Tampilan dan Status Sword

- Setelah First Forging, Sword yang sama mendapat nama tampilan **Oathbound Sword**. Nama ini tidak menunjukkan bahwa Sword otomatis menjadi Netherite; material/tier Sword tetap mengikuti item yang dimiliki pemain dan proses upgrade vanilla.
- Setelah Final Forging dan aktivasi berhasil, nama tampilannya berubah menjadi **Oathstrike Sword**.
- Nama tersebut hanya nama tampilan dan tooltip pada Sword asli; bukan item type, registry item, atau jenis Sword baru.
- Setelah Final Forging, Sword menjadi **terbuka (tidak lagi terkunci dari drop/discard manual)** dan memperoleh perlindungan dari api: Sword tidak boleh terbakar/hancur oleh api atau lava, termasuk ketika materialnya masih Diamond.
- Selama status Oathbound, nama dan tooltip khusus harus dipertahankan dan tidak boleh bisa dihapus atau diganti melalui operasi Anvil biasa.

### Kunci Inventory

- Selama berstatus **Oathbound** (setelah First Forging dan sebelum Final Forging), Sword tidak dapat dibuang secara manual ke dunia, termasuk melalui tombol drop atau drag keluar dari inventory.
- Oathbound Sword tetap dapat dipindahkan antar-slot inventory; aturan pemindahan ke container dan perilaku saat pemain mati masih perlu ditetapkan.
- Setelah **Final Forging** berhasil dan Sword menjadi Oathstrike Sword, inventory lock tersebut dilepas: pemain boleh menjatuhkan atau membuang Sword secara manual.
- Oathstrike Sword tidak terbakar atau hancur ketika menjadi Item Entity di api/lava. Perlindungan ini tidak membuat Sword kebal terhadap penyebab kehancuran lain seperti Void.
- Lock Oathbound dan pelepasannya setelah Final Forging harus divalidasi di sisi server, bukan hanya bergantung pada tampilan GUI klien.

### Identitas Sword, Progress, dan Upgrade Material

Final Forging hanya mengaktifkan enchantment Oathstrike. **Final Forging bukan proses upgrade Diamond menjadi Netherite dan tidak mengubah material/tier Sword.** Upgrade material tetap merupakan pilihan pemain melalui Smithing Table vanilla, baik sebelum maupun sesudah Final Forging.

Arsitektur identitas yang dipilih Grand Leader atas delegasi Usuup:

1. **Unique UUID pada Sword:** ketika First Forging berhasil, Sword diberi UUID unik yang disimpan sebagai data khusus pada ItemStack (konsep implementasi: custom data component ArcaneVault). UUID ini adalah nomor seri Sword dan harus ikut terbawa saat item dipindahkan.
2. **World Persistent Registry:** data dunia/server menyimpan satu record otoritatif untuk setiap UUID Sword. Record mencakup status forging, lima counter quest, status final challenge/final forging, level Oathstrike, kill counter untuk leveling, dan status konflik duplikasi.
3. **Progress mengikuti Sword, bukan pemain/slot:** memindahkan Sword ke inventory lain, container, atau pemain lain tidak membuat progression baru dan tidak memutus progress. Siapa pun yang menggunakan Sword yang valid dapat meneruskan progression yang melekat padanya. Sword tidak terikat permanen pada pembuat, pembayar biaya forging, atau pemilik pertama.
4. **Sumber kebenaran:** item membawa UUID; World Persistent Registry menyimpan progression resmi. Sistem tidak boleh mempercayai nama, lore, slot inventory, atau data tampilan sebagai identitas.
5. **Vanilla Smithing Upgrade:** pemain boleh meng-upgrade Diamond Sword menjadi Netherite Sword melalui resep Smithing Table vanilla, dengan Smithing Template dan bahan vanilla yang normal. ArcaneVault tidak mengubah resep, biaya, atau perilaku vanilla.
6. **Identitas saat Smithing:** hasil upgrade wajib mempertahankan UUID, status Oathbound/Oathstrike, nama dan tooltip khusus, enchantment, serta seluruh progress yang ada. Bila transformasi Smithing vanilla 26.3 tidak mempertahankan komponen khusus sebagaimana diperlukan, gunakan transfer hook yang sempit pada transaksi Smithing tersebut. Verifikasi dengan GameTest.
7. **Tidak ada tier-up otomatis:** First Forging, quest, boss, dan Final Forging tidak pernah mengubah Diamond Sword menjadi Netherite Sword. Sword Diamond tetap Diamond setelah Final Forging sampai pemain sendiri melakukan upgrade vanilla.
8. **Pencegahan duplikasi:** jika dua instance Sword aktif dengan UUID yang sama terdeteksi, registry menandai UUID tersebut sebagai konflik dan menonaktifkan proc Oathstrike serta penambahan progress untuk semua instance yang terdeteksi memiliki UUID itu. Item tidak otomatis dihapus atau dipilih salah satunya sebagai pemenang. Konflik harus diselesaikan sebelum UUID dapat digunakan kembali.
9. **Batas deteksi duplikasi:** sistem hanya dapat mendeteksi instance yang masuk ke cakupan pemeriksaan server (misalnya inventory, container, item entity, atau chunk yang sedang dimuat). Salinan yang tersembunyi pada data eksternal atau chunk yang belum dimuat tidak dapat dijamin terdeteksi seketika. Preview output Smithing/Anvil juga tidak boleh dianggap sebagai duplikasi aktif sebelum output benar-benar diambil.

Registry tetap disimpan secara persisten pada data dunia. **Pemulihan konflik hanya boleh dilakukan operator server:** operator memegang Sword yang ingin dipertahankan di main hand lalu menjalankan perintah pemulihan, dengan contoh sintaks `/arcanevault oathstrike recover-held`. Server membuat UUID baru untuk Sword tersebut dan memindahkan seluruh status/progress dari record lama. UUID lama ditandai `REVOKED` secara permanen (tombstone); semua salinan lain yang masih membawa UUID lama tetap tidak valid, termasuk yang baru dimuat kemudian. Tidak ada pemilihan Sword asli atau penghapusan otomatis. Jika semua salinan hilang, pemulihan hanya melalui backup atau tindakan administratif khusus; record lama tidak dihapus otomatis.


## 3. Quest Pembukaan — Paralel

Setelah First Forging berhasil, kelima quest pembukaan langsung terbuka **secara bersamaan**. Progress masing-masing quest berjalan paralel; pemain tidak perlu menyelesaikan quest satu per satu.

| No. | Quest | Objektif |
|---|---|---|
| I | **Defender of the Realm** | Menangkan **5 Raid**. |
| II | **Slayer's Duty** | Kalahkan **500 hostile mobs** menggunakan Sword yang terikat pada progression Oathstrike. |
| III | **Shield of the Realm** | Blokir **100 serangan** menggunakan Shield yang memiliki **Preservation III**. |
| IV | **Guardian of the Village** | Kalahkan **100 Illager** menggunakan Sword yang terikat pada progression Oathstrike. |
| V | **A Cure for the Plague** | Sembuhkan **50 Zombie Villagers** hingga kembali menjadi Villager. |

Aturan interaksi progress:

- Satu kill Illager dengan Sword progression yang valid dapat menambah progress **Guardian of the Village** dan, jika target juga memenuhi klasifikasi hostile mob, **Slayer's Duty**.
- Guardian of the Village wajib menggunakan Sword progression yang sama; senjata lain atau sumber damage lain tidak mendapat kredit.
- Shield of the Realm hanya menghitung serangan yang benar-benar berhasil diblokir ketika pemain menggunakan Shield dengan enchantment **Preservation III**. Shield biasa atau Shield dengan Preservation I/II tidak menambah progress quest ini.
- Preservation aktif pada blokir yang berhasil: pemain memperoleh Resistance dan Absorption; level efek masing-masing mengikuti level enchantment pada Shield.
- A Cure for the Plague menghitung Zombie Villager yang berhasil disembuhkan menjadi Villager; satu Zombie Villager tidak boleh dihitung lebih dari satu kali.
- Progress quest harus persisten dan server-authoritative. Attribution rules yang dipilih Grand Leader:
  - **Defender of the Realm:** Raid dihitung ketika berhasil dimenangkan; progression Sword harus berada di main hand pemain pada saat kemenangan Raid tercatat.
  - **Slayer's Duty / Guardian of the Village:** pemain yang melakukan kill valid dengan progression Sword yang sama menerima progress. Kill Illager yang juga hostile dapat menambah kedua quest.
  - **Shield of the Realm:** Oathbound Sword progression berada di main hand dan Shield dengan Preservation III berada di offhand ketika blokir berhasil. Hanya blokir yang benar-benar mencegah serangan dihitung.
  - **A Cure for the Plague:** ketika pemain memulai proses curing Zombie Villager, sistem mencatat UUID Sword progression yang sedang dipegang di main hand. Jika Zombie Villager itu berhasil sembuh, progress diberikan pada Sword yang tercatat; satu Zombie Villager hanya dapat memberi kredit sekali.
- Satu kemenangan Raid hanya dihitung satu kali untuk Sword progression terkait; Sword tersebut harus berada di main hand pemain yang mendapat kredit ketika kemenangan dicatat.
- Slayer's Duty dan Guardian of the Village hanya menerima kill dengan final hit melee langsung dari Sword progression yang valid. Illager yang memenuhi klasifikasi hostile mob dapat menambah kedua counter sekaligus.
- Untuk curing, UUID Sword progression di main hand dicatat saat proses curing dimulai. Progress diberikan ke Sword itu hanya setelah Zombie Villager berhasil menjadi Villager; tiap entity hanya dapat dihitung satu kali.
- Event Raid, successful shield block, final-hit attribution, dan curing attribution tetap harus diverifikasi terhadap API Minecraft 26.3.

## 4. Final Challenge — The Fallen Oathkeeper

**The Fallen Oathkeeper** adalah boss terakhir yang berkaitan dengan Oathkeeper's Heirloom dan warisan kesatria terdahulu.

Alur yang disetujui:

1. Sword progression menyelesaikan kelima quest pembukaan.
2. Encounter The Fallen Oathkeeper untuk Sword tersebut dapat dihadapi.
3. Setelah boss dikalahkan dengan kill credit yang valid, pemain menerima Oathkeeper's Sigil yang ditujukan khusus untuk UUID Sword progression itu.
4. Pemain menjalani Final Forging dengan Sword dan Sigil yang UUID targetnya cocok.
5. Oathstrike I aktif pada Sword yang sama.

**Oathkeeper's Sigil — spesifikasi ACC:**

- Bentuk fisik: vanilla **Enchanted Book**, tetapi bukan Stored Enchantment Oathstrike dan bukan buku enchantment biasa. Buku hanya berfungsi sebagai katalis Final Forging; penggunaan Anvil biasa untuk memasang Oathstrike harus ditolak.
- Data khusus: ArcaneVault marker, **Sigil UUID**, **Target Sword UUID**, payload identitas **Oathstrike I**, dan status valid/consumed.
- Satu Sword memperoleh satu Sigil melalui keberhasilan mengalahkan boss yang terkait dengan Sword itu. Hadiah ini **100% terjamin**, bukan undian loot table.
- Sigil boleh dipindahkan/diberikan kepada pemain lain, tetapi hanya dapat dipakai bersama Sword yang Target Sword UUID-nya cocok.
- Saat Final Forging sukses, Sigil UUID ditandai consumed secara permanen. Salinan lain dengan Sigil UUID sama tidak dapat digunakan lagi.
- Validasi selalu menggunakan marker dan data internal; nama/lore bukan bukti keabsahan.
- Lore yang disetujui:
  - "The final vow of a fallen knight."
  - "A seal that awakens the oath within its bearer."
  - "Required for Final Forging."

**Detail encounter boss tetap ditunda:** arena, pemanggilan, atribut, serangan, dan pola pertarungan belum dirancang. Mekanisme yang mengikat encounter boss ke Sword UUID perlu diaudit saat sesi boss; jaminan hadiah Sigil 100% dan pengikatan Target Sword UUID sudah ACC.

## 5. Final Forging dan Aktivasi

Final Forging menggunakan **GUI Anvil vanilla yang dimodifikasi secara khusus oleh ArcaneVault**, sama seperti First Forging.

- Input: Oathbound Sword yang UUID/progression-nya valid dan **Oathkeeper's Sigil** dengan marker valid serta `Target Sword UUID` yang sama persis dengan UUID Sword.
- Syarat: kelima quest pembukaan selesai dan The Fallen Oathkeeper telah dikalahkan untuk Sword progression yang sama.
- Biaya final: **500 level XP total**.
- Biaya 500 level merupakan biaya tetap; biaya enchantment vanilla dan prior work penalty tidak ditambahkan.
- Operasi khusus harus mengganti perhitungan biaya default untuk transaksi Final Forging saja. Anvil untuk operasi lain tetap vanilla.
- Biaya 500 level melampaui batas biaya Anvil vanilla sebesar 39 level. Final Forging harus memakai jalur perhitungan, tampilan biaya, validasi, dan pembayaran server-authoritative khusus yang hanya berlaku untuk input Final Forging yang sah. Operasi Anvil biasa tetap vanilla; jangan menaikkan batas global.
- Jika input, status quest/boss, UUID, atau XP tidak valid/tidak cukup, transaksi harus ditolak tanpa mengonsumsi Sigil, Sword, atau XP.
- XP dan Sigil hanya dikonsumsi ketika pemain benar-benar mengambil output. Saat itu transaksi server-authoritative dan atomik memvalidasi Sword/UUID, kelima quest, kemenangan boss untuk Sword itu, kecocokan Target Sword UUID pada Sigil, status Sigil, dan XP; membayar tepat 500 level; mengonsumsi Sigil; mengubah status Sword yang sama menjadi Oathstrike Sword; serta memberikan enchantment **Oathstrike I**. Enchantment lain dan data identitas Sword tetap dipertahankan. Seluruh perubahan harus berhasil bersama dan hanya terjadi satu kali; preview output tidak membuat duplikat.
- Dalam Creative, biaya XP mengikuti perilaku Anvil vanilla; syarat quest, boss, UUID Sword, Sigil, dan transaksi server tetap wajib valid.
- Final Forging **hanya mengaktifkan Oathstrike**. Proses ini tidak mengubah material Sword; Diamond tetap Diamond dan Netherite tetap Netherite.
- Setelah Final Forging, manual drop/discard lock dilepas dan perlindungan api/lava untuk Sword diaktifkan.
- Oathkeeper's Sigil menggunakan Enchanted Book vanilla sebagai item fisik, dengan marker data ArcaneVault dan payload Oathstrike I. Buku tersebut hanya valid sebagai katalis Final Forging; penggunaan Anvil biasa untuk memasang Oathstrike dari Sigil harus ditolak. Sigil dikonsumsi hanya pada transaksi Final Forging yang berhasil.
- Lore Sigil sudah final dan disetujui; data desain Sigil (marker, Sigil UUID, Target Sword UUID, Oathstrike I payload, consumed status) juga sudah ditetapkan. Yang tersisa adalah pemetaan struktur data/API 26.3, feedback forging, dan recovery teknis jika transaksi terganggu.


## 6. Oathstrike Advancements

**Status: ACC desain Usuup — 10 custom Minecraft Advancements.** Each milestone has its own named advancement, icon, trigger, and vanilla advancement toast. These are commemorative milestones only; they grant no extra XP, items, or gameplay power.

| # | Advancement | Icon | Trigger |
|---:|---|---|---|
| 1 | **A Remnant of an Oath** | Echo Shard | The player obtains the marked Oathkeeper's Heirloom. |
| 2 | **The First Vow** | Diamond Sword | The player takes the Oathbound Sword output after First Forging. |
| 3 | **The Realm Stands** | Ominous Banner | Complete Defender of the Realm: win 5 Raids. |
| 4 | **A Sword's Burden** | Iron Sword | Complete Slayer's Duty: 500 valid hostile-mob kills using the progression Sword. |
| 5 | **The Shield Endures** | Shield | Complete Shield of the Realm: 100 successful blocks with Preservation III and the progression Sword in main hand. |
| 6 | **Village's Last Line** | Crossbow | Complete Guardian of the Village: 100 Illager kills using the progression Sword. |
| 7 | **A Cure for the Plague** | Golden Apple | Complete A Cure for the Plague: cure 50 Zombie Villagers, credited to the Sword recorded when curing began. |
| 8 | **Lay the Oath to Rest** | Nether Star | Defeat The Fallen Oathkeeper and receive the server-confirmed boss kill credit. |
| 9 | **The Final Seal** | Enchanted Book | The player obtains the marked Oathkeeper's Sigil. |
| 10 | **The Oath Awakens** | Netherite Sword | The player takes the Oathstrike Sword output after Final Forging. |

### Advancement rules

- Each of the five mini-quest Advancements is granted independently when its matching quest reaches its full objective. Partial progress never grants the completed-quest advancement.
- Item acquisition advancements validate the dedicated ArcaneVault marker; item name or lore alone is insufficient.
- Forging advancements trigger only after output is taken and the server commits the complete transaction. Merely displaying the output preview grants nothing.
- Boss defeat advancement is granted to the player credited with the kill. Sigil acquisition advancement is granted to the player who actually obtains the marked Sigil.
- Quest advancements are player-specific and awarded once per player when their valid action completes the Sword-bound quest. The quest counters themselves remain attached to the Sword and may continue if the Sword changes holder.
- Suggested frame types are fixed as follows: **Task** for the Heirloom root and five mini-quest advancements; **Goal** for First Forging, boss defeat, and Sigil acquisition; **Challenge** for Final Forging.
- Use custom server-authoritative criterion triggers when vanilla triggers cannot reliably validate the marked item, Sword UUID, quest completion, or forging transaction.
- The root advancement is **A Remnant of an Oath**. The advancement tree must not depend on a normal Oathstrike enchanted-book loot path; Oathstrike remains excluded from Penchant and ordinary enchanting.

This 10-advancement set, its titles, triggers, icons, and no-extra-rewards policy are ACC-approved by Usuup. Tree layout: **A Remnant of an Oath** is the root; **The First Vow** is the next milestone; the five quest advancements plus **Lay the Oath to Rest** and **The Final Seal** form parallel branches; **The Oath Awakens** is the final milestone. Exact advancement JSON and custom criterion implementation still require API verification on Minecraft 26.3.

## 7. Combat Oathstrike

Oathstrike mempertahankan aturan combat yang sebelumnya disetujui untuk rancangan Oathstrike.

### Kondisi Proc

Oathstrike hanya dapat proc apabila seluruh kondisi berikut terpenuhi:

1. Pemain melakukan hit yang berhasil menggunakan Sword dengan Oathstrike.
2. Target adalah hostile mob.
3. Pemain tidak sedang melompat.
4. Durability Sword mencukupi untuk membayar biaya tambahan Oathstrike pada level tersebut, selain wear normal dari serangan vanilla.
5. Cooldown pemain telah selesai.

Ketentuan tambahan:

- Swing yang meleset tidak pernah memicu Oathstrike.
- Proc gagal tetap menghasilkan hit normal tanpa bonus Oathstrike.
- Target non-hostile tidak dapat memicu proc.
- Saat cooldown aktif, hit tetap menghasilkan damage normal.
- Jika sisa durability tidak cukup untuk menanggung surcharge tanpa membuat Sword hancur oleh surcharge itu, proc dibatalkan; hit vanilla tetap berjalan dan tidak ada surcharge yang dibayar.
- Luck tidak memengaruhi peluang proc.
- Hanya satu roll peluang dilakukan pada setiap hit valid; tidak ada RNG berlapis.

### Peluang Proc, Bonus Damage, dan Biaya Durability

| Level | Peluang proc | Bonus damage | Biaya durability |
|---|---:|---:|---:|
| I | 50% | +50% | 8 |
| II | 55% | +100% | 12 |
| III | 60% | +150% | 16 |
| IV | 67,5% | +175% | 20 |
| V | 75% | +200% | 24 |

Aturan damage:

- Bonus Oathstrike dihitung hanya dari **base Attack Damage stat Sword** yang digunakan.
- Sharpness, Strength, potion, dan modifier damage lain tidak menjadi bagian dari basis bonus Oathstrike.
- Bonus Oathstrike ditambahkan sebagai damage tersendiri pada hit yang berhasil proc; bukan mengalikan seluruh damage yang telah dimodifikasi.
- Rumus konsep: `OathstrikeBonus = BaseSwordAttackDamage × OathstrikeBonusPercent`.
- Critical hit vanilla dinonaktifkan ketika pemain menggunakan Sword dengan Oathstrike. Hit yang tidak proc tetap menjadi hit normal.
- Cooldown: **1 detik per pemain**, dimulai hanya setelah proc berhasil.
- Feedback proc: suara khusus bernuansa magis, burst partikel ungu/putih di sekitar target, dan indikator Action Bar singkat `OATHSTRIKE!`. Tidak menggunakan impact frames, camera shake, atau layar berkedip.
- Bonus damage ditambahkan sebagai kontribusi damage pada serangan yang sama sebelum mitigasi armor dan Resistance, bukan sebagai hit kedua. Basis bonus tetap hanya Base Sword Attack Damage; bonus tidak boleh memicu proc/enchantment hit tambahan.

**Kebijakan durability sudah ACC:** ketika proc berhasil, biaya tambahan Oathstrike **ditambahkan** di atas pengurangan durability normal dari serangan vanilla. Contoh Level I: vanilla wear + 8 durability Oathstrike. Biaya tambahan Oathstrike adalah nilai tetap pada tabel dan tidak dikurangi oleh Unbreaking; Unbreaking tetap memengaruhi wear vanilla sesuai perilaku normalnya. Proc gagal, cooldown aktif, target tidak valid, atau proc yang dibatalkan karena durability tidak cukup tidak membayar biaya tambahan Oathstrike.

Audit implementasi masih wajib menentukan hook damage, urutan mitigasi armor/resistance, cara menjamin bonus tidak diterapkan dua kali, dan kompatibilitas combat mod. Uji juga kasus ketika sisa durability mendekati biaya gabungan vanilla + Oathstrike.

## 8. Peningkatan Level Oathstrike

Setelah aktif pada Level I, Oathstrike ditingkatkan melalui kill progression khusus ArcaneVault, bukan Penchant.

| Perkembangan | Kill yang dibutuhkan |
|---|---:|
| I → II | 2.000 |
| II → III | 4.000 |
| III → IV | 6.000 |
| IV → V | 8.000 |
| **Total** | **20.000** |

Aturan:

- Kill hanya dihitung jika final hit melee langsung diberikan menggunakan Sword yang memiliki Oathstrike tersebut.
- Kill dengan Axe, Bow, Crossbow, sumber damage lain, atau Sword lain tidak dihitung.
- Progress tersimpan pada Sword yang bersangkutan.
- Progress tidak dipengaruhi Penchant.
- Setiap target kill berlaku untuk tahap saat ini. Setelah level naik, counter tahap direset menjadi nol; kelebihan kill dari tahap sebelumnya tidak dibawa ke tahap berikutnya.
- Definisi final hostile mob, kill credit, dan pencegahan kredit ganda harus diaudit terhadap API Minecraft 26.3.

## 9. Hal Teknis yang Masih Terbuka

1. Preservation menggunakan progression default Penchant 0.6.2+mc26.3 tanpa custom override. Balancing khusus ditangguhkan; enchantment ini boleh di-rework pada masa mendatang jika Usuup ingin membukanya kembali.
2. Audit transaksi Anvil First Forging (200 level) dan Final Forging (500 level) pada Minecraft 26.3, termasuk transaksi atomik, creative behavior, reconnect/interruption, dan pencegahan duplikasi output.
3. Implementasikan/tes marker serta payload Sigil, UUID target, konsumsi permanen, jaminan hadiah 100%, dan pencegahan aplikasi melalui Anvil biasa.
4. Verifikasi item identity UUID + World Persistent Registry/SavedData, scanning instance yang dapat diperiksa, command operator untuk recover, tombstone `REVOKED`, dan perilaku salinan yang baru dimuat.
5. Verifikasi trigger quest: Raid victory, successful shield block, hostile/Illager final hit, dan Zombie Villager cure completion.
6. Audit hook combat, urutan mitigasi damage, suppression critical vanilla, pencegahan proc/damage ganda, serta kondisi durability gabungan vanilla wear + surcharge.
7. Verifikasi transfer seluruh identity/progression ketika Smithing upgrade vanilla Diamond → Netherite.
8. Verifikasi perlindungan fire/lava hanya pada Sword Item Entity setelah Final Forging dan bahwa Grindstone tidak dapat menghapus Oathstrike/UUID.
9. Desain encounter **The Fallen Oathkeeper** (arena, pemanggilan, atribut, pola serangan, dan mekanik boss) — **sengaja ditunda**.

## 10. Batas Implementasi

- Ini adalah **ACC desain/progress blueprint**, bukan ACC coding.
- Jangan membuat item Oathstrike, resep Heirloom, boss, loot, atau gameplay code Oathstrike sebelum detail terbuka yang relevan dikunci dan Usuup memberikan ACC coding. Resource dummy `arcanevault:preservation` adalah pengecualian yang sudah dibuat sebagai placeholder tanpa efek; jangan menganggapnya sebagai implementasi Preservation final.
- Jangan membuat item bernama Oathbound Sword. Oathbound hanya status progression pada Sword asli.
- Jangan menyediakan jalur loot book, Enchanting Table, Villager, Anvil book, atau Penchant untuk Oathstrike.
- Audit API harus menggunakan Minecraft Java 26.3, Fabric, Java 25, dan Mojang Official Mappings.


## Oathbound — Shared Weapon Forging Architecture and Official Names (15-12-2026)

**Status: Direction selected by the owner; Sword-first execution roadmap chosen (Option B).** This is a shared long-term architecture. It does not authorize coding any weapon path beyond the currently approved implementation scope.

### Shared identity

- **Oathbound** is the pre-awakening status granted to one original vanilla weapon during **First Forging** with a valid **Oathkeeper's Heirloom**. Oathbound is not itself an enchantment and is not a separate item type named "Oathbound Sword".
- First Forging attaches a unique UUID to the selected weapon and creates its authoritative progression record in world-persistent data.
- The approved Heirloom/First Forging material requirements are shared across all five weapon paths. Do not add weapon-specific ingredients or extra material costs; only the selected vanilla weapon input differs by path.
- The player permanently chooses one weapon path for that forging progression: Sword, Axe, Hoe, Shield, or Crossbow. One Heirloom/forging progression cannot branch into multiple weapon paths or create multiple bound weapons.
- The UUID follows the original weapon stack through supported inventory/container transfers and vanilla Smithing transformations. The world-persistent registry is authoritative; display name, lore, slot, or client-side UI must never be treated as identity proof.
- Oathbound grants no final weapon enchantment by itself. It is transformed only after the required progression and a valid matching Oathkeeper's Sigil are committed through **Final Forging**.
- Shared First Forging uses the approved Heirloom concept and a fixed **200-level XP** cost. Shared Final Forging uses the matching Sigil and a fixed **500-level XP** cost. These values supersede the historical 30/35-level values in this document.
- Both forging costs exceed the vanilla Anvil's 39-level limit. Implement a narrowly scoped server-authoritative special forging transaction for those exact operations; do not globally change vanilla Anvil behavior or cost limits. Costs are fixed totals and do not add vanilla enchantment-combination costs or prior-work penalties.
- UUID creation, XP payment, catalyst consumption, and status/enchantment transformation happen atomically only when the player takes the output. Preview must not consume inputs, charge XP, or create active progression.

### Official enchantment names by weapon path

| First Forging weapon | Status before Final Forging | Enchantment after successful Final Forging |
|---|---|---|
| Sword | Oathbound | **Oathstrike** |
| Axe | Oathbound | **Oathbreaker** |
| Shield | Oathbound | **Oathaegis** |
| Hoe | Oathbound | **Oathreap** |
| Crossbow | Oathbound | **Name pending** |

- **Oathstrike** remains exclusive to Sword. It must not be registered or applied to the other weapon types.
- Oathbreaker, Oathaegis, and Oathreap are official selected names for their respective weapon paths. Their five skill levels and mechanics are future design work and must reflect each weapon's own identity rather than copying Oathstrike.
- The Crossbow enchantment name is intentionally deferred until ranged-weapon development begins. Do not invent a placeholder name.
- Every weapon path is planned to have five skill levels after Final Forging, but each path requires its own design/approval and enchantment identity.
- The Oathkeeper's Sigil is bound to one Target Weapon UUID and one path. It may be transferred to another player, but only the matching weapon can consume it; the Sigil UUID can be consumed only once.

### Execution priority — Option B

1. Complete and approve the current Sword Lunge/Whirlwind corrections.
2. Implement shared identity/UUID registry and Sword First Forging with Oathkeeper's Heirloom.
3. Implement the five parallel Sword opening quests.
4. Design and implement The Fallen Oathkeeper Sword-mode encounter, including the approved Adaptive Counter direction and guaranteed UUID-bound Sigil reward. Arena, summon, attributes, attacks, and exact counter rules require a separate design approval before coding.
5. Implement Sword Final Forging with the matching Sigil to activate **Oathstrike I**.
6. Complete end-to-end Survival, persistence, duplication, multiplayer, and Smithing regression checks. Freeze the Sword path as the reference blueprint before beginning the other weapon paths.

### Scope boundary

- The current development target remains the Sword path and Oathstrike Levels I–V.
- Axe/Oathbreaker, Hoe/Oathreap, Shield/Oathaegis, and Crossbow remain future weapon paths; no code, registry entry, skill node, or combat behavior for them is authorized by this concept record alone.
- Do not infer Diamond/Netherite-style tier requirements for vanilla Shield or Crossbow. Exact eligible-item predicates for non-Sword paths must be mapped before those paths are developed, without inventing additional weapon-specific ingredients.
- This section records naming, shared identity architecture, and execution order. Boss encounter details and all non-Sword skill mechanics remain open for their respective design stages.

# 26.3 - Quarry - [02-12-2026]

> **Status:** Rebalance Quarry ditetapkan Grand Leader atas delegasi Usuup pada 3 Desember 2026. Implementasi menaikkan bonus per stack untuk memperjelas dampak pada early/mid game dan memberi scaling lebih kuat pada late game. Build CI dan tes in-game tetap wajib.

## 1. Konsep dan Hubungan dengan Efficiency

Quarry adalah enchantment pasif pendamping **Efficiency**. Quarry hanya aktif bila Efficiency dan Quarry berada pada **ItemStack yang sama**. Tanpa Quarry, Efficiency vanilla bekerja normal; tanpa Efficiency, Quarry tidak memberi bonus.

Quarry meningkatkan kontribusi mining speed dari Efficiency saja. Quarry tidak mengalikan kecepatan dasar tool, Haste, Mining Fatigue, atau modifier BLOCK_BREAK_SPEED, dan tidak menggunakan Potion Effect Haste.

## 2. Poin Mining dan Akumulasi Stack

- Setiap block yang berhasil dihancurkan dengan ItemStack aktif yang memiliki Quarry + Efficiency memberikan poin berdasarkan hardness block.
- Rumus poin per block: \`P = min(Hardness / 3.5, 1)\`.
- Satu poin penuh setara dengan satu stack Quarry.
- Maksimum kontribusi dari satu block adalah satu poin; block dengan hardness minimal 3.5 memberikan satu poin penuh.
- Contoh: hardness 0.5 = 0.143 poin; 1 = 0.286; 2 = 0.571; 3 = 0.857; dan hardness 3.5 atau lebih = 1 poin.
- Sistem mengukur progres mining aktual dari server. Memegang tool, menahan tombol tanpa progress, atau sekadar melihat block tidak menambah progres valid.
- Data poin dan waktu progress disimpan pada ItemStack itu sendiri. Dua tool Quarry tidak berbagi progress.

## 3. Peluruhan Progress

- Setiap progres mining valid memperbarui waktu progress terakhir dan menghentikan decay yang sedang berjalan.
- Setelah **5 detik** tanpa progres mining valid, Quarry mulai kehilangan **1 stack per detik**.
- Sisa poin pecahan dipertahankan selama setidaknya satu stack utuh masih ada.
- Ketika jumlah stack mencapai 0, sisa poin pecahan ikut dihapus.
- Berpindah target block tidak langsung mereset progress. Jika pemain kembali menghasilkan progres valid sebelum decay menghabiskan stack, progress yang tersisa tetap dapat digunakan.
- Progress tiap ItemStack meluruh secara independen, termasuk ketika tool tidak sedang dipegang.

## 4. Level dan Bonus

| Level | Maksimum stack | Bonus per stack | Bonus maksimum |
|---|---:|---:|---:|
| **Quarry I** | **3** | **+10%** | **+30%** |
| **Quarry II** | **5** | **+12%** | **+60%** |
| **Quarry III** | **7** | **+16%** | **+112%** |

Persentase adalah pengali terhadap kontribusi Efficiency `(EfficiencyLevel² + 1)`, **bukan** persentase langsung dari total kecepatan tool. Bonus stack dijumlahkan secara aditif. Hanya stack utuh yang memberi bonus speed; poin pecahan mengisi progress menuju stack berikutnya. Dampak akhir pada mining speed juga dipengaruhi material tool dan blok yang ditambang.

## 5. Penggabungan Mining Speed

- Quarry menghitung kontribusi Efficiency pada atribut MINING_EFFICIENCY sebagai EfficiencyLevel² + 1.
- Bonus Quarry menambahkan persentase dari kontribusi tersebut ke atribut MINING_EFFICIENCY.
- Modifikasi disimpan sebagai transient attribute modifier server-side yang aktif saat ItemStack Quarry + Efficiency berada di main hand.
- Haste, Mining Fatigue, dan BLOCK_BREAK_SPEED tetap berada pada tahap vanilla masing-masing dan tidak dikalikan oleh Quarry.
- Quarry tidak memecahkan block secara otomatis dan tidak mengubah loot atau durability.

## 6. Visual Progress

- Progress visual menggunakan gradasi yang dibuka oleh level: Quarry I biru → cyan; Quarry II biru → cyan → merah; Quarry III biru → cyan → merah → ungu.
- Batas level membatasi warna maksimum yang dapat dicapai.
- Progress bar gradasi pada tooltip ItemStack sudah menjadi bagian dari prototype.
- Visual gradient/glow langsung pada model tool ketika dipegang, serta kepadatan/intensitas partikel yang mengikuti bonus, **belum diimplementasikan** dan tidak boleh dianggap telah lulus pengujian.

## 7. Penchant dan Sumber Perolehan

Quarry tetap menjadi enchantment **Common** yang tersedia pada pilihan default Penchant Table dan tidak membutuhkan enchanted book Unique sebagai kunci bookshelf. Penchant definition prototype menggunakan biaya XP 8, kebutuhan buku 15, dan progress factor 75/25 sebagai **nilai sementara**, bukan balancing final. Nilai-nilai ini menunggu ACC Usuup setelah pengujian progres gameplay.

Quarry didukung oleh item tag \`#minecraft:enchantable/mining\`, yang mencakup Pickaxe, Axe, Shovel, Hoe, dan Shears pada vanilla 26.3. GameTests mengonfirmasi pemilihan table untuk Pickaxe, Axe, Shovel, dan Hoe. Shears masuk tag tersebut, tetapi belum dipilih oleh enchanting-generation test; jalur Anvil/Penchant-nya tetap perlu diverifikasi sebelum dianggap didukung secara penuh. Item modded dapat bergabung melalui tag yang sesuai. Mekanik aktifnya tetap mensyaratkan Efficiency pada ItemStack yang sama.

## 8. Status Implementasi dan Pengujian

**Sudah dikodekan pada prototype:**
- Native enchantment Quarry Level I–III.
- Per-ItemStack progress points dan waktu progress.
- Poin hardness dengan batas maksimum satu poin per block.
- Grace period 5 detik dan decay satu stack per detik.
- Penghapusan fraction saat stack count mencapai nol.
- Validasi Efficiency + Quarry pada ItemStack yang sama.
- Bonus speed hanya pada kontribusi Efficiency di MINING_EFFICIENCY.
- Tooltip bar gradasi dan informasi bonus.

**Belum diverifikasi / belum diimplementasikan:**
- Build CI dan pemuatan Mixin pada Minecraft 26.3.
- Uji in-game untuk progres, decay, split ItemStack, ganti tool, modded tools, dan multiplayer/dedicated server.
- Render gradient/glow pada model tool dan partikel yang mengikuti bonus.
- Biaya Penchant final dan balancing progres.
- Pengujian interaksi dengan mod lain yang memodifikasi atribut mining.

---

# 26.3 - Thermal Glide — [01-12-2026]

> **Status:** Konsep awal mendapat ACC desain dari Usuup. Enchantment dibatasi maksimum **Level I**. ACC ini belum mencakup angka balancing, rincian mekanik, atau izin coding.

## 1. Konsep

Thermal Glide adalah enchantment untuk **Elytra** yang memanfaatkan panas dari lingkungan untuk membantu pemain memperoleh sedikit daya angkat ketika sedang gliding.

- Enchantment memiliki **maksimum Level I**; tidak ada Level II atau seterusnya.
- Inspirasi awal: arus udara panas/thermal lift yang dapat membantu benda melayang.
- Arah mekanik yang disetujui: sumber panas di sekitar pemain dapat memberikan bantuan daya angkat saat gliding.
- Enchantment ini tidak dimaksudkan sebagai pengganti roket Firework atau penerbangan tanpa batas.

## 2. Hal yang Belum Diputuskan

1. Sumber panas apa yang memenuhi syarat (contoh awal: lava atau sumber panas lain); daftar final belum ditetapkan.
2. Jarak dan intensitas panas yang dapat dimanfaatkan.
3. Bentuk bantuan: lift vertikal, pengurangan kehilangan ketinggian, atau kombinasi yang lebih terkontrol.
4. Durasi, jeda, batas maksimum, dan aturan agar sumber panas tidak menghasilkan dorongan terus-menerus tanpa batas.
5. Interaksi dengan Firework Rocket, Elytra durability, air, hujan, dan dimensi berbeda.
6. Feedback visual/audio, serta batas partikel dan dampak performanya.

---

# 26.3 - Tailwind — [01-12-2026]

> **Status:** Tailwind dibatasi maksimum **Level I**. Revisi aktivasi disetujui Usuup; rincian operasional di bawah ditetapkan Grand Leader atas delegasi eksplisit Usuup.

## 1. Konsep

Tailwind adalah enchantment **Elytra** yang memberi dorongan kecepatan ketika arah gerak horizontal pemain saat gliding sejalan dengan arah pandang horizontalnya.

- Enchantment memiliki **maksimum Level I**; tidak ada Level II atau seterusnya.
- Pemain tidak perlu mengikuti arah angin dunia atau siklus angin tertentu.
- Pemeriksaan arah memberi toleransi **25°** agar efek tidak menuntut garis lurus sempurna.
- Tailwind tetap bersifat situasional: pemain harus sedang gliding, bergerak dengan kecepatan horizontal yang cukup, dan mengarahkan pandangannya kurang lebih ke arah pergerakannya.

## 2. Aturan aktivasi dan buff

- Arah dan kondisi aktivasi diperiksa server setiap tick saat pemain gliding dengan Elytra yang memiliki Tailwind; pemberian impuls kecepatan tetap dibatasi setiap **5 game tick**.
- Komponen vertikal diabaikan untuk pemeriksaan arah. Arah gerak horizontal harus berada dalam toleransi **25°** dari arah pandang horizontal pemain.
- Pemeriksaan arah memakai dot product minimal `cos(25°)` (sekitar **0,9063**).
- Kecepatan horizontal harus **minimal 0,40** dan **di bawah 2,15 blok/tick**.
- Setiap pemeriksaan yang valid menambahkan impuls **0,0125** pada arah gerak horizontal yang sedang ditempuh.
- Kecepatan horizontal hasil boost dibatasi maksimum **2,15 blok/tick**.
- Dorongan mengikuti arah gerak yang sudah ada, bukan mengubah arah pemain menuju crosshair. Tailwind tidak menambah lift vertikal.
- Cue partikel Cloud muncul setiap **6 game tick (0,3 detik)** selama syarat aktivasi terpenuhi.
- Tidak ada vektor angin dunia, pemilihan delapan arah kompas, atau pergantian arah berdasarkan seed/waktu.

## 3. Batas interaksi dan pengujian

- Efek hanya aktif selama pemain benar-benar gliding dengan Elytra dan enchantment Tailwind ada pada Elytra di slot dada.
- Firework Rocket dan efek gerakan dari mod lain tidak diubah atau diblokir oleh Tailwind. Pemeriksaan arah tetap mengevaluasi gerak horizontal aktual pada tick pemeriksaan.
- Uji arah tepat sejalan, deviasi di dalam 25°, deviasi di luar 25°, arah silang, serta arah gerak berlawanan dengan pandangan.
- Uji kecepatan di bawah 0,40, rentang aktif, dan pada/di atas batas 2,15 blok/tick.
- Uji feedback partikel setiap 6 tick (0,3 detik) dan pastikan Tailwind tidak mengubah komponen kecepatan vertikal.

---

# Acquisition & Penchant Integration

> **Status:** Rancangan sumber perolehan dan integrasi Penchant disetujui sebagai arah progresi. Angka peluang loot, bobot loot, biaya XP, dan kebutuhan bookshelf masih perlu balancing serta prototype test.

## 1. Sumber Perolehan Enchantment

| Enchantment | Kategori Penchant yang dituju | Sumber enchanted book | Akses awal |
|---|---|---|---|
| **Quarry** | **Common** | Tidak memerlukan buku penemuan | Tersedia langsung sebagai pilihan default Penchant Table |
| **Preservation** | **Common** | Tidak memerlukan buku penemuan | Tersedia langsung sebagai pilihan default Penchant Table; khusus Shield, Level I–III |
| **Gambler** | **Unique** | **Bastion Remnant** | Temukan bukunya; gunakan sebagai kunci bookshelf untuk membuka pilihan table |
| **Oathstrike** | **Tidak menggunakan Penchant** | **Rangkaian Forged Technique ArcaneVault** | Hanya melalui First Forging di Anvil, quest khusus, boss terakhir, dan Final Forging; bukan buku loot atau pilihan Penchant Table |
| **Thermal Glide** | **Unique** | **Nether Fortress** | Temukan bukunya; gunakan sebagai kunci bookshelf untuk membuka pilihan table |
| **Tailwind** | **Unique** | **Trial Chamber** | Temukan bukunya; gunakan sebagai kunci bookshelf untuk membuka pilihan table |

**Aturan distribusi:**
- Quarry dan Preservation tersedia sebagai pilihan Common/default Penchant Table. Preservation hanya boleh dipasang pada Shield.
- Gambler, Thermal Glide, dan Tailwind tidak dimasukkan ke pilihan default table. Oathstrike sepenuhnya dikecualikan dari sistem Penchant dan memiliki rangkaian forging/quest mandiri.
- Buku hasil loot untuk Gambler, Thermal Glide, dan Tailwind berfungsi sebagai **kunci untuk membuka pilihan enchantment pada Penchant Table Rework** melalui bookshelf/lectern di sekitar enchanting table. Aturan ini tidak berlaku untuk Oathstrike.
- Setelah pilihan terbuka, pemain memasukkan item target ke Penchant Table dan membayar kebutuhan XP, bookshelf, serta lapis lazuli yang ditentukan oleh Penchant.
- Gambler ditempatkan di Bastion agar tidak tersedia pada tahap awal permainan.
- Oathstrike tidak memiliki sumber loot dan tidak ditempatkan pada struktur mana pun. Akuisisi Oathstrike hanya melalui Forged Technique dan quest ArcaneVault. Tailwind berada di Trial Chamber sebagai sumber terpisah; kontainer/vault tepat untuk Tailwind dan pembagian bobot loot masih perlu ditentukan.
- Thermal Glide tetap berasal dari Nether Fortress.
- Angka peluang loot dan jumlah buku yang dijatuhkan belum ditentukan. Hindari membuat buku Unique terlalu umum atau menjamin satu buku pada setiap struktur.

## 2. Kebijakan Penchant Table

**Arah integrasi yang dipilih:**
- Gunakan **Penchant Table Rework** sebagai jalur utama untuk memilih dan memasang enchantment ArcaneVault.
- Gunakan **Bookshelf Placement** agar enchanted book temuan dapat membuka pilihan enchantment.
- Tabel menampilkan pilihan enchantment secara individual, masing-masing dengan kebutuhan XP dan jumlah buku; penggunaan table juga membutuhkan lapis lazuli sesuai mekanik Penchant.
- Quarry masuk daftar default. Enchantment Unique hanya muncul setelah bukunya ditemukan dan diletakkan pada bookshelf yang valid.
- **Thermal Glide dan Tailwind harus dapat dipasang langsung ke Elytra melalui Penchant Table Rework.** Jangan mensyaratkan Anvil sebagai satu-satunya jalur untuk Elytra.
- Batas level tetap ditentukan oleh definisi enchantment ArcaneVault: Gambler maksimum III; Thermal Glide dan Tailwind maksimum I.

**Catatan kompatibilitas Elytra:**
- Elytra harus menjadi item target yang valid khusus untuk Thermal Glide dan Tailwind pada Penchant Table Rework.
- Jangan langsung memasukkan Elytra ke tag umum `#penchant:enchantment_container`. Pada Penchant 0.6.2+mc26.3, tag tersebut ditujukan untuk item yang boleh menerima semua enchantment dan secara default mencakup Book serta Enchanted Book. Memasukkan Elytra ke tag umum itu berisiko membuat enchantment lain yang tidak sesuai ikut tersedia untuk Elytra.
- Gunakan dukungan target item spesifik untuk Thermal Glide/Tailwind dan uji langsung di versi Penchant yang dipakai. Jika Table Rework tidak menerima Elytra melalui definisi enchantment biasa, buat adapter/integrasi yang sempit; jangan membuka seluruh enchantment untuk Elytra.
- Elytra tidak perlu dibuat kompatibel dengan enchanting table vanilla. Targetnya adalah Penchant Table Rework.

## 3. Integrasi Leveling Penchant

Penchant membuat enchantment dimulai dari Level I dan menaikkan level melalui penggunaan item. Definisi Penchant dapat mengatur:
- `progress_cost_factor`: kebutuhan progres untuk naik level;
- `experience_cost`: biaya level XP saat memasang enchantment melalui table;
- `book_requirement`: jumlah buku yang diperlukan di sekitar table.

Arahan balancing:
- **Preservation:** maksimum Level III. Progression mengikuti pengaturan **default Penchant 0.6.2+mc26.3** tanpa custom factor atau override dari ArcaneVault. Leveling tetap mengikuti aktivitas penggunaan item yang secara default diakui Penchant; tidak ada rumus biaya khusus buatan ArcaneVault. Keputusan ini sementara dan Preservation dapat di-rework pada masa mendatang.
- **Gambler:** maksimum Level III. Progress Level I → II → III harus menengah-tinggi dan meningkat; angka faktor Penchant belum ditetapkan sampai diuji pada siklus durability nyata.
- **Thermal Glide dan Tailwind:** maksimum Level I, sehingga tidak memiliki progres level lanjutan.
- **Quarry:** mengikuti level maksimum dan balancing progres yang dicatat pada bagian Quarry. **Oathstrike tidak menggunakan leveling Penchant**; peningkatan Level I–V mengikuti kill progression mandiri ArcaneVault yang telah ditetapkan pada Bagian 8 (2.000/4.000/6.000/8.000 kill per tahap).
- Progress Penchant berasal dari penggunaan gameplay yang valid. Perubahan durability internal yang dibuat oleh efek enchantment tidak boleh dihitung sebagai penggunaan kedua atau menghasilkan progress credit tambahan.
- `experience_cost` adalah biaya untuk memasang enchantment pada table, bukan biaya XP setiap kali efek enchantment aktif.

**Path definisi Penchant yang didokumentasikan:** `data/arcanevault/penchant/definition/<enchantment>.json`. Struktur final harus diverifikasi terhadap versi Penchant yang dipakai.

## 4. Target Versi dan Batas Verifikasi

- Target integrasi: **Penchant 0.6.2+mc26.3** untuk Minecraft Java 26.3, Fabric.
- Versi tersebut berstatus **beta**. Dokumentasi Penchant menyatakan sebagian besar modded enchantment seharusnya bekerja, tetapi modul table rework dan kompatibilitas mod enchanting lain tetap perlu diuji.
- Prototype wajib membuktikan: Quarry tampil sebagai pilihan default; buku Unique yang relevan membuka pilihan Gambler, Thermal Glide, dan Tailwind; Oathstrike tidak muncul pada Penchant Table dan tidak memiliki loot book; Thermal Glide/Tailwind dapat dipasang pada Elytra melalui Penchant Table; item lain tidak menerima enchantment yang tidak kompatibel; progres penggunaan dan biaya XP/bookshelf berperilaku benar.
- Jangan menganggap kompatibilitas berhasil hanya dari format datapack/JSON atau compile. Uji di Minecraft 26.3 dengan Penchant dan dedicated server.

## 5. Modul Penchant — Arah Awal

- **Table Rework:** ON.
- **Bookshelf Placement:** ON.
- **Loot Rework:** gunakan hanya setelah distribusi Unique ArcaneVault dapat diuji dan tidak mengacaukan loot vanilla secara tidak diinginkan.
- **No Anvil Books:** belum diputuskan; modul ini mengubah perilaku Anvil secara global, sehingga perlu ACC terpisah bila ingin memaksa semua enchanted book hanya digunakan melalui table.
- **Durability Rework:** OFF pada prototype awal agar tidak mengubah aturan Mending/Unbreaking vanilla saat mekanik Gambler sedang diuji.
- **Randomized Librarians:** OFF pada prototype awal agar sumber enchantment khusus tetap mengikuti lokasi loot yang dirancang.

---

## Status ACC dan batas implementasi

- **ACC desain Usuup:** Thermal Glide — maksimum Level I.
- **ACC desain Usuup:** Tailwind — maksimum Level I; sumber perolehan dipindahkan ke Trial Chamber.
- **ACC desain Usuup:** Gambler berasal dari Bastion Remnant.
- **Historical ACC snapshot (03-12-2026; forging costs superseded):** Oathstrike memakai combat Level I–V, 10 custom Advancements beserta ikon/frame/tree, five quest progression, First Forging dan Final Forging pada Anvil GUI khusus tanpa biaya tambahan/prior-work. Nilai biaya historis 30/35 level pada snapshot ini telah diganti oleh keputusan terbaru 200/500 level. First Forging hanya untuk Diamond/Netherite Sword yang belum pernah ditempa; UUID baru dibuat setelah output diambil. Heirloom memakai dua Shield biasa. Preservation I–III adalah Common/default Penchant Table untuk Shield, memberi Resistance + Absorption 5 detik pada successful block dengan refresh timer tanpa stack; leveling sementara mengikuti pengaturan default Penchant apa adanya tanpa custom factor, dan dapat di-rework di masa depan. Sigil adalah Enchanted Book katalis bertanda khusus dengan Sigil UUID, Target Sword UUID, payload Oathstrike I, status consumed, dan guaranteed 100% boss reward yang terikat pada Sword; lore disetujui. UUID + World Persistent Registry menyimpan progression; duplicate UUID dikunci dan dipulihkan operator lewat UUID baru, record lama menjadi `REVOKED` tombstone. Quest attribution dan boss prerequisites ditentukan. Combat level/proc/durability serta 2k/4k/6k/8k kill progression per-stage (reset per tahap, no overflow carry) ditetapkan. Oathbound manual-drop lock, post-forging unlock, fire/lava Item Entity protection, Grindstone/Smithing identity preservation ditetapkan. Boss encounter detail tetap ditunda. Oathstrike tidak menggunakan loot book atau Penchant.
- **ACC desain Grand Leader atas delegasi eksplisit Usuup:** Gambler maksimum Level III; peluang aktivasi dasar Level I 0,5%, Level II 0,75%, dan Level III 1,0%. Level tidak mengubah tier odds, WIN/LOSE odds, atau besaran efek.
- **Arah progresi Penchant:** Quarry tersedia di default table; enchantment khusus dibuka menggunakan enchanted book dari sumber loot masing-masing. Elytra harus dapat menerima Thermal Glide dan Tailwind langsung melalui Penchant Table Rework.
- Preservation untuk sementara memakai progression default Penchant 0.6.2+mc26.3 tanpa custom override; balancing khusus ditangguhkan karena enchantment dapat di-rework di masa depan. Angka loot, biaya XP, kebutuhan bookshelf, serta balancing faktor leveling Gambler/Quarry masih menunggu balancing/prototype test.
- Belum ada ACC untuk coding.

---

*Status diperbarui: 3 Desember 2026 — Usuup ACC enam bagian rancangan lanjutan Oathstrike: detail Preservation/Penchant, First & Final Forging, payload/UUID Oathkeeper's Sigil, UUID conflict recovery, implementasi quest/advancement, dan audit combat/proteksi Sword. Pada konfirmasi lanjutan, Usuup memilih progression default Penchant untuk Preservation tanpa custom balancing; enchantment boleh di-rework di masa depan. Detail encounter The Fallen Oathkeeper tetap ditunda. Semua keputusan di dokumen ini adalah ACC desain, bukan ACC coding.*


---

# Oathbound → Oathstrike — Final Master Specification (ACC 2026-12-15)

> **Status:** FULL DESIGN ACC by Usuup. This section records the complete Stage 1–4 product specification. It is documentation only until each stage receives its execution turn. Current execution authorization is limited to Stage 0 implementation and release 2.5.0; Stage 1–4 must not be coded or built as part of that work.

## Stage 1 — First Forging: Oathkeeper's Heirloom

### Heirloom item and acquisition
- Physical carrier: vanilla Echo Shard, carrying a dedicated ArcaneVault marker and approved custom identity/lore. It is not a new registered item.
- Approved 3×3 recipe: Gold Ingot / Totem of Undying / Gold Ingot; vanilla Shield / Echo Shard / vanilla Shield; Gold Ingot / Iron Block / Gold Ingot.
- The Heirloom marker, not display name alone, determines validity.

### First Forging transaction
- First Forging uses the vanilla Anvil UI with one eligible vanilla weapon and the valid Heirloom.
- The Sword path accepts Diamond Sword or Netherite Sword. Shared Oathbound architecture supports five permanent weapon choices (Sword, Axe, Hoe, Shield, Crossbow); exact vanilla item predicates for non-Sword paths must be validated when those stages are implemented and must not be guessed.
- Fixed cost: **200 player XP levels**. This dedicated forging transaction bypasses the vanilla 39-level Anvil cap and all additional vanilla prior-work/combination surcharge. Ordinary Anvil operations remain unchanged.
- Preview is read-only. Only taking output may atomically validate inputs and requirements, create/assign the unique weapon UUID, debit XP, consume the Heirloom, and register Oathbound state. Failure leaves inputs, XP, item data, and registry unchanged.
- Weapon path choice is permanent for that Heirloom progression; one Heirloom cannot branch into multiple Oathbound weapons. Shared material requirements are identical for all five weapon choices; no weapon-specific ingredients or extra costs may be added.

### Oathbound identity and visual state
- Oathbound is a shared pre-awakening **status**, not an enchantment and not a new weapon item. The original vanilla weapon remains the same ItemStack identity with a unique UUID attached; progression follows that UUID, not player, inventory slot, or current holder.
- Display name is gold (§6) with enchantment glint. Tooltip explicitly shows “Oathbound (Unawakened)” and the weapon UUID.
- Manual dropping is allowed (Q and drag-out). Do not install a manual-drop lock.
- As a dropped Item Entity, Oathbound weapon is immune to fire, lava, explosions, and cactus, and never despawns.
- It is Soulbound on player death: death must not destroy or lose it. It may move through containers or transfer to another player; UUID and progression remain attached.

## Stage 2 — Five parallel opening quests

All five quests activate in parallel after First Forging and are stored against the Oathbound weapon UUID.

| Quest | Target | Credit conditions |
|---|---:|---|
| Defender of the Realm | 5 Raid victories | Bound Sword in main hand when victory is recorded. |
| Slayer's Duty | 500 hostile mobs | Direct final-hit melee kill using the bound Sword. |
| Shield of the Realm | 100 successful blocks | Bound Sword in main hand and Shield with Preservation III in offhand; count actual blocked attacks only. |
| Guardian of the Village | 100 Illagers | Direct final-hit melee kill using the same bound Sword. An eligible Illager may also count toward Slayer's Duty. |
| A Cure for the Plague | 50 Zombie Villagers | Capture Sword UUID when curing begins; award once when conversion successfully completes. |

- Quest counters are server-authoritative, persistent, and attached to the bound weapon UUID. Transfer to another player preserves progress.
- Show numeric real-time progress directly in the Oathbound Sword tooltip, e.g. “Slayer's Duty: 145/500 Hostiles”. A completed quest changes to green ✓.
- Each quest independently unlocks its corresponding one of the five opening Advancement milestones at 100%. Advancement milestones do not replace UUID-bound numeric counters.
- These five opening quests are not the separate Oathstrike Level I–V ability progression.

## Stage 3 — The Fallen Oathkeeper

### Access, summon, and arena dimension
- Boss becomes summonable only after all five opening quests are complete for the exact Oathbound weapon UUID.
- Summon interaction: while holding that Oathbound Sword, **Shift + Right Click a vanilla Anvil**. Present one confirmation step before committing summon/teleport.
- Teleport player into a dedicated, empty **Void Arena Dimension** with no terrain generation and no natural mob spawning, to keep it lightweight.
- Save the player's exact origin location/dimension before entry. Return player to that origin after boss victory, defeat, or surrender.
- Arena architecture is supplied later by Usuup as a self-built Structure Block NBT file at data/arcanevault/structure/oathkeeper_arena.nbt. Do not implement a permanent arena generator or fabricate an arena structure before that asset is supplied. Dimension/encounter must be designed to load/use the supplied NBT when it arrives.

### Boss entity, equipment, attributes, phases, and bar
- Entity base: Skeleton, immune to sunlight burning.
- Equipment: full Netherite Armor with Protection IV and Unbreaking X.
- Max health: **300 HP (150 hearts)**.
- Knockback Resistance: **0.7**.
- Two phases: Phase 1 from 100% through 50% HP; Phase 2 below 50% HP.
- Custom boss bar title: **The Fallen Oathkeeper**. Render a three-stop gradient: dark green #145A32 → red #E53935 → purple #8E44AD.

### Adaptive Counter observation and response
Observe the player's actions and weapon over a rolling 5-second window:
- Shield blocks **≥2 times** → equip Axe and use the Axe response set: **Shatter Guard**, **Iron Cleave**, **Earth Slam**.
- Player surface distance **>7.0 blocks for ≥3 seconds**, or player holds Bow/Crossbow → equip Crossbow and use: **Piercing Volley**, **Suppressing Shot**, **Scatter Bolt**.
- Repeated melee offense (**≥4 hits within 3 seconds**) → equip Shield and use: **Aegis Bash**, **Oath Wall**, **Deflect Stance**.
- Player remains in almost the same position (**movement <1.5 blocks over ≥4 seconds**) → equip Hoe and use: **Reaper's Pull**, temporary Cobweb **Root Snare**, **Harvest Strike**.
- If none of those patterns dominates / behavior is balanced → equip Sword and use: **Oathbound Dash**, **Twin Oath**, **Fallen Retinue**.
- Minimum weapon-switch cooldown: **6 seconds in Phase 1**, **4 seconds in Phase 2**.
- Before a heavy attack, play a metallic clang and emit particles for a **1.0-second telegraph**.
- Thresholds and response names are final. Detailed per-skill damage, reach, duration, projectile properties, and exact AI execution must remain within these approved response families; any new mechanic or changed threshold requires renewed ACC.

### Victory and Oathkeeper's Sigil
- Defeating the boss guarantees exactly one Oathkeeper's Sigil targeted to the challenger Sword UUID.
- Give it directly to the player's inventory. If inventory is full, drop it as an Item Entity immune to destruction and never despawning.
- Record victory in the World Persistent Registry against the Sword UUID. Reward delivery and victory persistence must be duplicate-safe and recoverable.

## Stage 4 — Final Forging: Oathkeeper's Sigil

- Physical carrier: vanilla Enchanted Book with dedicated ArcaneVault marker, unique Sigil UUID, Target Sword UUID, Oathstrike I payload, consumed state, and approved lore. It is a forging catalyst, not a normal Oathstrike enchanted book.
- Final Forging combines the matching Oathbound Sword and Sigil in the vanilla Anvil UI.
- Requirements: same target Sword UUID, all five quests complete for that UUID, boss victory recorded for that UUID, Sigil valid/unconsumed, and player has **500 XP levels**.
- Use a dedicated transaction to bypass the vanilla 39-level Anvil cap and vanilla prior-work surcharge without changing ordinary Anvil behavior.
- Preview changes nothing. Taking output atomically validates, deducts exactly 500 levels, consumes the Sigil once, and transforms the same weapon into **Oathstrike Sword (Oathstrike I)**. Preserve Sword UUID and all other item data/enchantments. Wrong UUID, wrong weapon, invalid/consumed Sigil, missing prerequisite, or insufficient XP must fail without partial mutation.
- On success play an Anvil impact followed by Totem/Beacon chime and emit gold/purple particles. Sword's Oathbound visual state becomes Oathstrike; UUID remains unchanged.

## Stage 0 — Lunge & Whirlwind correction acceptance criteria (release 2.5.0)

Stage 0 is the only implementation scope currently authorized:
1. Targeted Lunge is eligible only when target surface gap is **>2.5 and ≤7.0 blocks**. A target beyond 7.0 must not be pulled; perform the ordinary short forward dash instead.
2. Targeted gap-closer requires server-side clear line of sight. A solid-block obstruction cancels targeted pulling; never pull the player through a wall.
3. Successful Targeted Lunge stops at **2.75-block surface gap** and deals **50% of the weapon's base Sword attack damage** to the targeted enemy at safe-stop completion, with the approved light slash sound/particles. It must not double-hit the target along the travel segment.
4. Successful Lunge grants **70% fall-damage reduction** for the next landing occurring within **40 ticks**. Only one landing consumes the mitigation; it expires unused after 40 ticks. It affects fall damage only, not other damage sources. Clear state on death/disconnect. Repeated Lunge refreshes/extends deterministically and never stacks beyond 70%.
5. Whirlwind may activate immediately after Lunge when its own requirements are ready. Lunge must not create a shared cross-skill cooldown. Whirlwind retains its own trigger (3 Sweeping Attacks), cost (8 Leyline XP), and cooldown (8 seconds).
6. Whirlwind inherits **50% of Sword enchantment effects** for Sharpness/Smite/Bane bonus damage, Fire Aspect duration, and Knockback strength. Strike Critical and vanilla critical effects are excluded from Whirlwind.
7. Preserve existing Oathstrike mechanics outside these corrections, including Lunge XP cost/charges, Samsara, level cap, and unrelated Advancement behavior.
8. Add GameTests for target range boundaries (2.5, 7.0, just outside), >7.0 fallback, clear/blocked line of sight, safe-stop damage exactly once, fall mitigation duration/expiry/single-use/other-damage isolation/cleanup/refresh, immediate Lunge→Whirlwind availability, enchantment scaling, and critical-effect exclusion.
9. No Stage 1–4 code, registry, dimension, boss, quest, forging transaction, item marker, or structure generation may be included in the 2.5.0 implementation.



---

## Stage 0 — 2.5.0 release verification

- **Release Build:** #461 — passed using the release profile.
- **GameTest:** #307 — 81/81 required tests passed.
- **Artifact:** arcane-vault-2.5.0.jar, 228,037 bytes.
- **SHA-256:** 831dfddad8c665bbb531623122485534a257ae7a0eb12461163b837d9d60031a.
- **Client verification:** pending owner in-game checklist.
- **Scope boundary:** Stage 1–4 are fully documented and ACC-approved but remain unimplemented in 2.5.0.

