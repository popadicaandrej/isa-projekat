"""Spiskovi realnih imena, mesta i tekstova od kojih seed slaze podatke."""

FIRST_NAMES = [
    # domaca
    "Marko", "Jelena", "Petar", "Ana", "Nikola", "Milica", "Stefan", "Jovana", "Luka", "Ivana", "Nemanja", "Teodora",
    "Lazar", "Marija", "Filip", "Katarina", "Vuk", "Sara", "Dušan", "Tijana", "Aleksa", "Anđela", "Đorđe", "Nina",
    "Milan", "Sofija", "Uroš", "Mina", "Bojan", "Tamara", "Ognjen", "Dragana", "Miloš", "Jovan", "Andrej", "Isidora",
    "Vladimir", "Kristina", "Igor", "Maja", "Lena", "Pavle", "Vanja", "Mihajlo", "Hana", "Strahinja", "Dunja", "Relja",
    "Lara", "Viktor", "Aleksandar", "Aleksandra", "Branislav", "Biljana", "Bogdan", "Bojana", "Boris", "Branka",
    "Darko", "Danijela", "Dejan", "Dijana", "Dragan", "Gordana", "Goran", "Jasmina", "Ivan", "Jadranka", "Jakov",
    "Ljiljana", "Lazar", "Marina", "Matija", "Mirjana", "Momčilo", "Nataša", "Nenad", "Olivera", "Predrag", "Radmila",
    "Rade", "Sanja", "Saša", "Slađana", "Slobodan", "Snežana", "Srđan", "Svetlana", "Tihomir", "Vesna", "Veljko",
    "Zorana", "Zoran", "Željka", "Željko", "Emilija", "Mateja", "Danilo", "Iva", "Novak", "Ljubica", "Miroslav",
    "Mila", "Radovan", "Nevena", "Vasilije", "Ksenija", "Đurđa", "Spasoje", "Andrija", "Milena", "Branko", "Jana",
    "Dimitrije", "Neda", "Ilija", "Vera", "Kosta", "Zlata", "Konstantin", "Olga", "Arsenije", "Petra", "Sava",
    "Kalina", "Vukašin", "Magdalena", "Nikolina", "Tara", "Tadija", "Ema", "Lea", "Mia", "Žarko", "Gavrilo",
    # strana
    "John", "Emma", "Liam", "Olivia", "Noah", "Ava", "James", "Isabella", "William", "Sophia", "Benjamin", "Mia",
    "Lucas", "Charlotte", "Henry", "Amelia", "Alexander", "Harper", "Daniel", "Evelyn", "Michael", "Abigail",
    "Matthew", "Emily", "David", "Elizabeth", "Joseph", "Sofia", "Samuel", "Ella", "Thomas", "Grace", "Oliver",
    "Chloe", "George", "Lily", "Jack", "Zoe", "Ethan", "Nora", "Luca", "Giulia", "Marco", "Francesca", "Matteo",
    "Chiara", "Lorenzo", "Alessia", "Hans", "Anna", "Lukas", "Lena", "Jonas", "Hannah", "Felix", "Leonie", "Pierre",
    "Camille", "Louis", "Chloé", "Hugo", "Manon", "Pablo", "Lucía", "Javier", "Carmen", "Diego", "Elena", "João",
    "Beatriz", "Tiago", "Inês", "Piotr", "Agnieszka", "Jakub", "Zuzana", "Tomáš", "Kateřina", "Mehmet", "Elif",
    "Emre", "Zeynep", "Hiroshi", "Yuki", "Kenji", "Sakura", "Wei", "Mei", "Arjun", "Priya", "Omar", "Layla",
    "Ivan", "Olga", "Dmitri", "Natalia", "Erik", "Ingrid", "Lars", "Astrid", "Sven", "Freya", "Mateo", "Valentina",
]

LAST_NAMES = [
    # domaca
    "Petrović", "Petković", "Savić", "Petrov", "Stojanović", "Nikolić", "Marić", "Lukić", "Jovanović", "Ilić",
    "Popović", "Đorđević", "Pavlović", "Marković", "Kovačević", "Todorović", "Stanković", "Milošević", "Ristić",
    "Simić", "Kostić", "Mitrović", "Živković", "Obradović", "Tomić", "Vasić", "Lazić", "Bogdanović", "Radović",
    "Knežević", "Janković", "Đurić", "Kolarić", "Mladenović", "Babić", "Vuković", "Antić", "Ćirić", "Zorić",
    "Šarić", "Gajić", "Perić", "Filipović", "Bošković", "Matić", "Rakić", "Nedeljković", "Cvetković", "Aleksić",
    "Popadić", "Milenković", "Stevanović", "Pešić", "Marinković", "Kocić", "Ivanović", "Đukić", "Vučković",
    "Milićević", "Ranković", "Jović", "Spasić", "Radosavljević", "Nešić", "Luković", "Mićić", "Kostadinović",
    "Ignjatović", "Mihajlović", "Stojković", "Tasić", "Avramović", "Dimitrijević", "Ćosić", "Jevtić", "Despotović",
    "Arsić", "Milovanović", "Đokić", "Paunović", "Veličković", "Sretenović", "Blagojević", "Vidaković", "Đurđević",
    "Radivojević", "Jeremić", "Miljković", "Krstić", "Mirković", "Lalić", "Nenadović", "Pantić", "Stamenković",
    "Zdravković", "Gligorijević", "Vasiljević", "Jakovljević", "Jovičić", "Lazarević", "Miletić", "Nikolov",
    "Obradović", "Prodanović", "Radenković", "Savković", "Tadić", "Trifunović", "Urošević", "Vujić", "Zec",
    "Živanović", "Andrić", "Bjelica", "Bulatović", "Vujošević", "Dragić", "Grujić", "Ivković", "Jokić", "Kecman",
    "Lončar", "Maksimović", "Novaković", "Ostojić", "Pejić", "Radić", "Stanić", "Šećerov", "Tešić", "Vlahović",
    "Zarić", "Žugić", "Bajić", "Cvijić", "Damnjanović", "Erić", "Grbić", "Hadžić", "Jakšić", "Kuzmanović",
    "Lekić", "Mandić", "Nikšić", "Orlović", "Pavić", "Rajić", "Sekulić", "Tošić", "Uzelac", "Vukčević", "Bošnjak",
    "Čolić", "Ćurčić", "Dukić", "Gavrilović", "Herceg", "Ilijić", "Jelić", "Kalinić", "Ljubičić", "Mrđa",
    "Nedić", "Opačić", "Prica", "Ružić", "Stojić", "Šuković", "Tomašević", "Uglješić", "Vranješ", "Zlatković",
    "Dabić", "Erceg", "Galić", "Hrnjak", "Ivić", "Jurić", "Kovač", "Lović", "Marjanović", "Novović", "Ožegović",
    "Puzić", "Radulović", "Simonović", "Šakić", "Trajković", "Vukadinović", "Žikić", "Adamović", "Bogićević",
    "Cvetinović", "Čupić", "Đurović", "Golubović", "Ivanišević", "Jeftić", "Kujundžić", "Lukač", "Milutinović",
    # strana
    "Smith", "Johnson", "Williams", "Brown", "Jones", "Garcia", "Miller", "Davis", "Rodriguez", "Martinez",
    "Hernandez", "Lopez", "Gonzalez", "Wilson", "Anderson", "Thomas", "Taylor", "Moore", "Jackson", "Martin",
    "Lee", "Thompson", "White", "Harris", "Clark", "Lewis", "Robinson", "Walker", "Young", "Allen", "King",
    "Wright", "Scott", "Green", "Baker", "Adams", "Nelson", "Hill", "Campbell", "Mitchell", "Roberts", "Carter",
    "Phillips", "Evans", "Turner", "Parker", "Collins", "Edwards", "Stewart", "Morris", "Murphy", "Cook",
    "Rossi", "Russo", "Ferrari", "Esposito", "Bianchi", "Romano", "Colombo", "Ricci", "Marino", "Greco",
    "Müller", "Schmidt", "Schneider", "Fischer", "Weber", "Meyer", "Wagner", "Becker", "Schulz", "Hoffmann",
    "Martin", "Bernard", "Dubois", "Thomas", "Robert", "Richard", "Petit", "Durand", "Leroy", "Moreau",
    "García", "Fernández", "González", "Rodríguez", "Sánchez", "Pérez", "Gómez", "Díaz", "Silva", "Santos",
    "Ferreira", "Pereira", "Oliveira", "Costa", "Nowak", "Kowalski", "Wiśniewski", "Novák", "Svoboda", "Dvořák",
    "Yılmaz", "Kaya", "Demir", "Şahin", "Tanaka", "Suzuki", "Watanabe", "Kim", "Park", "Chen", "Wang", "Li",
    "Kumar", "Sharma", "Patel", "Hansen", "Johansson", "Larsen", "Nielsen", "Jensen", "Ivanov", "Smirnov",
    "Kuznetsov", "Popov", "Novikov", "Horvat", "Kovačič", "Nagy", "Tóth", "Szabó", "Papadopoulos", "Georgiou",
]

EMAIL_DOMAINS = ["gmail.com", "gmail.com", "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "icloud.com",
                 "proton.me", "mail.rs", "eunet.rs", "uns.ac.rs", "ftn.uns.ac.rs", "bg.ac.rs", "live.com", "gmx.de"]

# (grad, drzava, ulice)
PLACES = [
    ("Novi Sad", "Serbia", ["Bulevar oslobođenja", "Industrijska", "Futoški put", "Temerinska", "Kisačka"]),
    ("Beograd", "Serbia", ["Bulevar Mihajla Pupina", "Autoput za Zagreb", "Vojvode Stepe", "Zrenjaninski put"]),
    ("Niš", "Serbia", ["Bulevar Nemanjića", "Industrijska zona Sever", "Vizantijski bulevar"]),
    ("Kragujevac", "Serbia", ["Kralja Petra I", "Lepenički bulevar", "Industrijska"]),
    ("Subotica", "Serbia", ["Segedinski put", "Magnetna polja", "Ive Andrića"]),
    ("Čačak", "Serbia", ["Ljubićska", "Bulevar Vuka Karadžića"]),
    ("Porto", "Portugal", ["Rua de Santa Catarina", "Avenida da Boavista", "Rua do Almada"]),
    ("Felgueiras", "Portugal", ["Rua da Indústria", "Avenida Dr. Leonardo Coimbra"]),
    ("Braga", "Portugal", ["Rua do Souto", "Avenida da Liberdade"]),
    ("Milan", "Italy", ["Via Torino", "Corso Buenos Aires", "Via Tortona"]),
    ("Florence", "Italy", ["Via dei Calzaiuoli", "Via Pistoiese", "Viale Europa"]),
    ("Montebelluna", "Italy", ["Via Feltrina", "Via Montegrappa"]),
    ("Fermo", "Italy", ["Via Giovanni da Palestrina", "Contrada San Marco"]),
    ("Ho Chi Minh City", "Vietnam", ["Nguyen Trai", "Le Loi", "Dien Bien Phu"]),
    ("Hanoi", "Vietnam", ["Long Bien", "Tran Duy Hung", "Kim Ma"]),
    ("Dongguan", "China", ["Houjie Avenue", "Dongcheng Road"]),
    ("Putian", "China", ["Licheng Road", "Wenxian Road"]),
    ("Jinjiang", "China", ["Shiyi Road", "Chendai Road"]),
    ("Surabaya", "Indonesia", ["Jalan Raya Darmo", "Jalan Rungkut Industri"]),
    ("Tangerang", "Indonesia", ["Jalan Daan Mogot", "Jalan Gatot Subroto"]),
    ("Agra", "India", ["MG Road", "Sikandra Industrial Area"]),
    ("Chennai", "India", ["Anna Salai", "Ambattur Industrial Estate"]),
    ("León", "Mexico", ["Boulevard Adolfo López Mateos", "Calle Madero"]),
    ("Franca", "Brazil", ["Avenida Major Nicácio", "Rua Voluntários da Franca"]),
    ("Novo Hamburgo", "Brazil", ["Avenida Pedro Adams Filho", "Rua Bento Gonçalves"]),
    ("Elda", "Spain", ["Avenida de Chapí", "Calle Jardines"]),
    ("Alicante", "Spain", ["Avenida de Maisonnave", "Calle Mayor"]),
    ("Pirmasens", "Germany", ["Hauptstraße", "Zweibrücker Straße"]),
    ("Herzogenaurach", "Germany", ["Adi-Dassler-Straße", "Würzburger Straße"]),
    ("Northampton", "United Kingdom", ["Gold Street", "Wellingborough Road"]),
    ("Izmir", "Turkey", ["Kıbrıs Şehitleri Caddesi", "Atatürk Caddesi"]),
    ("Timișoara", "Romania", ["Bulevardul Revoluției", "Calea Aradului"]),
    ("Zlín", "Czechia", ["třída Tomáše Bati", "Dlouhá"]),
    ("Sarajevo", "Bosnia and Herzegovina", ["Zmaja od Bosne", "Džemala Bijedića"]),
    ("Tirana", "Albania", ["Rruga e Durrësit", "Bulevardi Zogu I"]),
    ("Varaždin", "Croatia", ["Zagrebačka ulica", "Optujska ulica"]),
]

FACTORY_WORDS = ["Nord", "Aurel", "Stella", "Forma", "Linea", "Opus", "Delta", "Atlas", "Vega", "Orion", "Prima",
                 "Terra", "Nova", "Alpha", "Sigma", "Fortis", "Merit", "Cobalt", "Granite", "Silver", "Danubius",
                 "Morava", "Fruška", "Adria", "Balkan", "Pacific", "Lotus", "Phoenix", "Sole", "Corso"]
FACTORY_KINDS = ["Footwear", "Shoe Works", "Leather Co.", "Manufacturing", "Atelier", "Sole Factory", "Textiles",
                 "Production", "Industries", "Workshop", "Obuća", "Calzaturificio", "Schuhfabrik"]

BRANDS = ["Maison Aurel", "Atelier Nord", "Verano", "Halden", "Koda", "Brava", "Lumen", "Ostra", "Calder", "Fjell",
          "Morrow", "Sable", "Tessera", "Vellum", "Corsa", "Alba"]

MODELS = ["Court Low", "Runner 02", "Achille", "Trail Mid", "Field Trainer", "Retro Low", "Archive Hi", "Linea",
          "Daily Low", "Strada", "Tennis 77", "Sample Runner", "Derby Sneaker", "Studio Slip-On", "City Mid",
          "Marathon 3", "Club Low", "Arc Runner", "Terra Hiker", "Velo Low", "Monaco Mid", "Pace 5", "Orbit",
          "Heritage 84", "Atlas Boot", "Drift", "Summit GTX", "Lido Mule", "Racer 90", "Canvas Classic"]
MATERIALS = ["Nappa", "Suede", "Leather", "Waxed", "Calf", "Knit", "Canvas", "Mesh", "Nubuck", "Patent",
             "Recycled", "Corduroy"]
COLORS = ["Black", "White", "Bone", "Navy", "Olive", "Sand", "Burgundy", "Grey", "Cream", "Forest", "Tan", "Ink",
          "Chalk", "Rust", "Stone", "Moss", "Cobalt", "Coral", "Sage", "Mocha", "Ivory", "Charcoal", "Lilac",
          "Mustard", "Teal"]

COMMENT_SENTENCES = [
    "Great fit right out of the box.", "Love these, wearing them every day.", "Runs a bit small, go half a size up.",
    "True to size for me.", "Super comfortable for long walks.", "Not what I expected from the photos.",
    "This is already my second pair.", "Build quality is top notch.", "Bought them as a gift and they loved them.",
    "Perfect for walking around the city.", "The leather is soft and smells great.", "Arrived in two days.",
    "Worth every dinar.", "A bit stiff the first week, then perfect.", "Can anyone compare these to the older model?",
    "Good for both city and light trails.", "Laces could be better, everything else is great.",
    "I take EU 42 in most brands and 42 fits here too.", "They look even better in person.",
    "Color is slightly darker than on the screen.", "The sole has great grip on wet pavement.",
    "Stitching came loose after a month, customer support replaced them.", "Very light, you barely feel them.",
    "Wide toe box, finally a pair that fits my feet.", "Narrow fit, not for wide feet.",
    "I wear them to the office with chinos.", "Still look new after half a year.",
    "Packaging was nice and eco friendly.", "Breathable enough for summer.", "Too warm for summer, great in autumn.",
    "Insole is removable, which is great for orthotics.", "Heel slips a little, thicker socks fix it.",
    "The suede needs a protective spray.", "Easy to clean with a damp cloth.", "Waited for the restock for weeks.",
    "Got them on sale, amazing deal.", "My kids want the same pair now.", "Best sneakers I have owned so far.",
    "Not great for running, fine for walking.", "The tongue keeps sliding to the side.",
    "Squeaky on smooth floors at first.", "Matches everything in my wardrobe.", "The reflective details are a nice touch.",
    "Feels premium for the price.", "Would love to see this model in more colors.",
    "Size chart on the site is accurate.", "I returned the first pair for a bigger size, exchange was quick.",
    "Arch support is better than expected.", "They break in really fast.", "Waterproof enough for light rain.",
    "Prefer the previous version of the sole.", "Bought two colors at once.", "Comfortable for twelve hour shifts.",
    "The white version gets dirty quickly.", "Excellent for travel, light in the suitcase.",
]

REPLY_SENTENCES = [
    "Thanks, that helps!", "Agree, same experience here.", "Which size did you take?", "Did they stretch over time?",
    "Mine came in a slightly different shade.", "Good to know, ordering now.",
    "How do they compare to the suede version?", "Same here, half a size up was right.",
    "Do they work with wide feet?", "Exactly my thoughts.", "Mine are three years old and still fine.",
    "Try the leather version, it is softer.", "Customer support was helpful for me too.",
    "I had the opposite experience.", "What socks do you wear with them?", "Thanks for the detailed review!",
    "Same problem with the laces here.", "Do they run narrow in the heel?", "Ordered after reading this, thanks.",
    "Can confirm, true to size.",
]
