# Menzomat privacy policy

[English](#english) · [Srpski](#srpski)

---

## English

Last updated: 26 December 2026

Menzomat is a free, open-source Android app that reads a student canteen card over NFC and shows what is stored on it. It is not affiliated with the student centers, the Universities of Novi Sad and Belgrade or ISIC.

**Short version: the app does not collect your data. It has no internet access, no account, no ads and no analytics. What it reads from your card stays on your phone unless you choose to send it somewhere.**

### Who is responsible

The app is made by Miša Stefanović, referred to here as "I", who can be reached at contact@misa.st. The card data the app reads stays on your phone and never reaches me, so I do not process it. I am the controller under the Law on Personal Data Protection of the Republic of Serbia only for the data in an email you choose to send me, such as a bug report.

### What the app handles

When you hold your card against the phone, the app reads the data stored on the card: the holder's name, card number, faculty, year of study, index number, meal balances, cash balance, last transaction, transaction counter, issue and expiry dates and the date of the last medical check. The app also reads the card's chip number. The card also holds the holder's national identification number. The app never decodes or shows it, but it is part of the raw data exactly as read from the card.

### Where it is stored

- The last card you read is stored in the app's private storage on your phone, so you can look at it without the card.
- Any other card is kept only once you save it, whether it is yours or someone else's. For a saved card the app keeps the city, name, faculty, index number and year of study, and one copy of the latest card, with its chip number and without the national identification number. Each new scan of that card replaces the copy.
- Meal history is off until you turn it on. While it is on, the app also keeps the meal, cash and transaction numbers of each scan of the saved cards, with their dates and the card's chip number. It starts from the saved copies.
- In the history you can add meals to a day or take them off, enter how many were eaten on days the card does not tell apart, and write a note for each meal. The app keeps the numbers you enter, the days they are for and the text of your notes. A note can hold anything you type, personal data too.
- History can also ask how many meals were eaten in a month before its first scan. The app then keeps the number of meals you enter for that month, or that you closed the question.
- If you close the notice that offers to save a card, the app remembers only that card's chip number, so that the notice stays closed.
- Your settings (theme, card type, colors, and whether meal history is on) are stored in the app's private storage too.
- All of this stays on your phone. It is excluded from Android backups and device transfers, so it does not go to cloud backups and is not copied to a new phone.
- If you add a home screen widget, it shows meals and the cash balance from the saved card you read last, or from the last card you read while none is saved, so anyone who sees your home screen can see them. It never shows a name, card number or faculty.

### How to delete it

- The trash icon on the Card tab deletes the card on screen and, if it was saved, its saved copy. Its meal history stays, with everything you entered in it and the name, city, faculty, index number and year of study.
- The trash icon in History deletes the meal history of the student shown, with the meals and notes you entered and the questions you closed. The saved card stays, and while history is on, a new history starts from its copy, without the meals the copy already shows.
- Clearing the text of a note deletes it. A note is only hidden while its meal is not in the history, for example after you take it off, and shows again once the meal is back.
- To remove a person's card and meals, first delete their saved card and then their history. The chip number of a card whose notice you closed stays until you save that card, clear the app's data or uninstall it. The file of your last bug report stays until your next report, or until you clear the data or uninstall.
- Turning history off deletes nothing. No more scans are added, and saved copies are still updated.
- Uninstalling the app deletes everything.

### What leaves your phone

Nothing, unless you act. NFC is the only Android permission the app asks for. The app has no internet permission, so it cannot send data anywhere by itself. It contains no advertising, analytics, crash-reporting or tracking code, and no third-party service receives data from it.

These are the only ways data can leave, and each one starts with you:

- **Share, copy or save the raw data.** The data goes to the app, clipboard or file you pick. It contains personal data, so be careful where you send it. The raw data of a card you just scanned includes the national identification number; a saved copy you open does not.
- **Report a bug.** The app opens a draft in your email app, addressed to contact@misa.st, with the card on the Card tab, the last one read or opened, attached as a file. That file can include the national identification number. Nothing is sent until you press send in your email app. If you send it, I receive the email and the attached card data, and your email provider handles it on its way. I use it only to find the problem or add support for your card, on the basis of your consent, which you give by sending the email and can withdraw at any time by asking me to delete it. I do not share it, and I delete the email and its attachment once the problem is fixed or your card is supported. Real card data is never published; the project's test data is made up.

Neither of them includes your meal history, the meals you entered or your notes.

### Children

The app is meant for students and is not directed at children under 13.

### Your rights

I hold no data about you except an email you chose to send me. For that data you have the right to:

- find out whether I hold data about you and get a copy of it,
- have it corrected or completed,
- have it deleted,
- have its use restricted,
- get it in a common, machine-readable format, or have it passed to someone else,
- object to its use,
- withdraw your consent at any time, without affecting what was done before.

To use any of these rights, write to contact@misa.st. I answer within 30 days at the latest.

If you think your data has been handled against the law, you can file a complaint with the Commissioner for Information of Public Importance and Personal Data Protection of the Republic of Serbia (https://www.poverenik.rs).

### Changes

If this policy changes, the date above changes and the new text is published at this address. The full history is in the project's public repository: https://github.com/MikMik1011/menzomat

### Contact

Miša Stefanović, contact@misa.st

---

## Srpski

Poslednja izmena: 26. decembar 2026.

Menzomat je besplatna Android aplikacija otvorenog koda koja preko NFC-a čita studentsku menza karticu i prikazuje šta je na njoj zapisano. Nije povezana sa studentskim centrima, univerzitetima u Novom Sadu i Beogradu niti sa ISIC-om.

**Ukratko: aplikacija ne prikuplja vaše podatke. Nema pristup internetu, nalog, reklame ni analitiku. Ono što se pročita sa kartice ostaje na telefonu, osim ako sami odlučite da ga pošaljete negde.**

### Ko je odgovoran

Aplikaciju pravi Miša Stefanović, u daljem tekstu „ja”, dostupan na contact@misa.st. Podaci kartice koje aplikacija pročita ostaju na vašem telefonu i nikada ne stižu do mene, pa ih ja ne obrađujem. Rukovalac po Zakonu o zaštiti podataka o ličnosti Republike Srbije sam samo za podatke iz e-pošte koju mi sami pošaljete, na primer prijave greške.

### Šta aplikacija obrađuje

Kada karticu prislonite uz telefon, aplikacija čita podatke zapisane na kartici: ime vlasnika, broj kartice, fakultet, godinu studija, broj indeksa, stanje obroka, stanje novca, poslednju transakciju, brojač transakcija, datume izdavanja i isteka i datum poslednjeg lekarskog pregleda. Aplikacija čita i broj čipa kartice. Na kartici se nalazi i JMBG vlasnika. Aplikacija ga nikada ne dekodira niti prikazuje, ali je deo sirovih podataka onako kako su pročitani sa kartice.

### Gde se čuva

- Poslednja pročitana kartica čuva se u privatnoj memoriji aplikacije na vašem telefonu, da biste je mogli pogledati bez kartice.
- Svaka druga kartica čuva se tek kada je sačuvate, bilo da je vaša ili tuđa. Za sačuvanu karticu aplikacija čuva grad, ime i prezime, fakultet, broj indeksa i godinu studija, kao i jednu kopiju kartice u poslednjem pročitanom stanju, sa brojem čipa i bez JMBG-a. Svako novo čitanje te kartice zamenjuje kopiju.
- Istorija obroka je isključena dok je sami ne uključite. Dok je uključena, aplikacija čuva i podatke o obrocima, novcu i transakcijama iz svakog čitanja sačuvanih kartica, sa datumima i brojem čipa kartice. Počinje od sačuvanih kopija.
- U istoriji možete da dodate obroke nekom danu ili da ih sklonite s njega, da unesete koliko ih je pojedeno u danima koje kartica ne razlikuje i da uz svaki obrok napišete belešku. Aplikacija čuva brojeve koje unesete, dane na koje se odnose i tekst beležaka. U belešci može da bude bilo šta što upišete, pa i lični podaci.
- Istorija može i da pita koliko je obroka u nekom mesecu pojedeno pre prvog čitanja. Aplikacija tada čuva broj obroka koji unesete za taj mesec ili to da ste pitanje zatvorili.
- Ako zatvorite obaveštenje koje nudi čuvanje kartice, aplikacija pamti samo broj čipa te kartice, da bi obaveštenje ostalo zatvoreno.
- Podešavanja (tema, vrsta kartice, boje i to da li je istorija obroka uključena) takođe se čuvaju u privatnoj memoriji aplikacije.
- Sve ovo ostaje na vašem telefonu. Isključeno je iz Android rezervnih kopija i prenosa na drugi uređaj, pa ne odlazi u rezervne kopije u oblaku i ne kopira se na novi telefon.
- Ako na početni ekran dodate vidžet, on prikazuje obroke i stanje novca sa poslednje pročitane sačuvane kartice, a dok nijedna nije sačuvana, sa poslednje pročitane kartice, pa ih može videti svako ko vidi vaš početni ekran. Nikada ne prikazuje ime, broj kartice ni fakultet.

### Kako se briše

- Ikonica korpe na ekranu Kartica briše prikazanu karticu i, ako je bila sačuvana, njenu sačuvanu kopiju. Istorija obroka za nju ostaje, zajedno sa svim što ste u nju uneli, imenom i prezimenom, gradom, fakultetom, brojem indeksa i godinom studija.
- Ikonica korpe na ekranu Istorija briše istoriju obroka prikazanog studenta, zajedno sa obrocima i beleškama koje ste uneli i pitanjima koja ste zatvorili. Sačuvana kartica ostaje, a dok je istorija uključena, od njene kopije počinje nova istorija, bez obroka koji se na kopiji već vide.
- Beleška se briše kada joj obrišete tekst. Dok njenog obroka nema u istoriji, na primer kada ga sklonite, beleška je samo sakrivena i ponovo se vidi kada se obrok vrati.
- Da biste uklonili karticu i obroke jedne osobe, prvo obrišite njenu sačuvanu karticu, pa zatim njenu istoriju. Broj čipa kartice čije ste obaveštenje zatvorili ostaje dok tu karticu ne sačuvate, ne obrišete podatke aplikacije ili je ne deinstalirate. Datoteka poslednje prijave greške ostaje do sledeće prijave, odnosno dok ne obrišete podatke aplikacije ili je ne deinstalirate.
- Isključivanje istorije ne briše ništa. Nova čitanja se više ne dodaju, a sačuvane kopije se i dalje osvežavaju.
- Deinstalacijom aplikacije briše se sve.

### Šta napušta telefon

Ništa, osim ako vi to ne pokrenete. NFC je jedina Android dozvola koju aplikacija traži. Aplikacija nema dozvolu za internet, pa sama ne može nigde da šalje podatke. Ne sadrži reklame, analitiku, izveštavanje o padovima ni kod za praćenje, i nijedna spoljna usluga od nje ne prima podatke.

Ovo su jedini načini da podaci napuste telefon, i svaki počinje od vas:

- **Deljenje, kopiranje ili čuvanje sirovih podataka.** Podaci idu u aplikaciju, privremenu memoriju ili datoteku koju izaberete. Sadrže lične podatke, pa pazite kome ih šaljete. Sirovi podaci upravo pročitane kartice sadrže i JMBG, a sačuvana kopija koju otvorite ga ne sadrži.
- **Prijava greške.** Aplikacija otvara nacrt u vašoj aplikaciji za e-poštu, upućen na contact@misa.st, sa karticom sa ekrana Kartica (poslednjom pročitanom ili otvorenom) u prilogu. Ta datoteka može sadržati i JMBG. Ništa se ne šalje dok vi ne pritisnete slanje u aplikaciji za e-poštu. Ako pošaljete, ja primam poruku i priložene podatke kartice, a vaš pružalac e-pošte ih prenosi. Koristim ih samo da pronađem grešku ili dodam podršku za vašu karticu, na osnovu vašeg pristanka, koji dajete slanjem poruke i možete ga povući u bilo kom trenutku tako što zatražite brisanje. Ne delim ih, a poruku i prilog brišem čim se greška ispravi ili vaša kartica dobije podršku. Stvarni podaci kartica se nikada ne objavljuju; probni podaci u projektu su izmišljeni.

Ni jedno ni drugo ne sadrži istoriju obroka, obroke koje ste uneli ni vaše beleške.

### Deca

Aplikacija je namenjena studentima i nije usmerena na decu mlađu od 13 godina.

### Vaša prava

Ne čuvam nikakve podatke o vama, osim e-pošte koju ste mi sami poslali. Za te podatke imate pravo da:

- saznate da li čuvam podatke o vama i dobijete njihovu kopiju,
- zatražite da se isprave ili dopune,
- zatražite da se obrišu,
- zatražite da se njihova upotreba ograniči,
- dobijete ih u uobičajenom, mašinski čitljivom obliku ili da se prenesu nekom drugom,
- uložite prigovor na njihovu upotrebu,
- povučete pristanak u bilo kom trenutku, bez uticaja na ono što je urađeno pre toga.

Da biste iskoristili neko od ovih prava, pišite na contact@misa.st. Odgovaram najkasnije u roku od 30 dana.

Ako smatrate da su vaši podaci obrađivani suprotno zakonu, možete podneti pritužbu Povereniku za informacije od javnog značaja i zaštitu podataka o ličnosti (https://www.poverenik.rs).

### Izmene

Ako se ova politika promeni, menja se datum iznad, a novi tekst se objavljuje na ovoj adresi. Cela istorija je u javnom repozitorijumu projekta: https://github.com/MikMik1011/menzomat

### Kontakt

Miša Stefanović, contact@misa.st
