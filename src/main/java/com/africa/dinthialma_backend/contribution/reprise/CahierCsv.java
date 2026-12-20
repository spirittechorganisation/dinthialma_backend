package com.africa.dinthialma_backend.contribution.reprise;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Lecture du cahier exporté en CSV (B41, lot 3), sans dépendance : une ligne par versement,
 * colonnes {@code telephone;date;montant;note} (note facultative, ordre libre, en-tête
 * obligatoire).
 *
 * <p>Tolère ce que produisent un tableur ou une saisie à la main : séparateur {@code ;}, {@code ,}
 * ou tabulation ; UTF-8 (avec ou sans BOM) ou Windows-1252 ; champs entre guillemets ; dates {@code
 * JJ/MM/AAAA}, {@code JJ-MM-AAAA}, {@code JJ.MM.AAAA} ou {@code AAAA-MM-JJ} ; montants avec espaces
 * ou points de milliers et suffixe {@code F} / {@code FCFA}. Logique pure, sans base.
 */
public final class CahierCsv {

  /** Taille maximale du fichier : 1 Mo. */
  public static final int OCTETS_MAX = 1024 * 1024;

  /** Nombre maximal de lignes de versement (hors en-tête et lignes vides). */
  public static final int LIGNES_MAX = 10_000;

  /** Montant maximal d'une ligne : garde-fou contre une colonne mal placée. */
  public static final BigDecimal MONTANT_MAX = new BigDecimal("100000000");

  private static final Map<String, String> COLONNES =
      Map.ofEntries(
          Map.entry("telephone", "telephone"),
          Map.entry("tel", "telephone"),
          Map.entry("phone", "telephone"),
          Map.entry("numero", "telephone"),
          Map.entry("date", "date"),
          Map.entry("jour", "date"),
          Map.entry("montant", "montant"),
          Map.entry("somme", "montant"),
          Map.entry("note", "note"),
          Map.entry("commentaire", "note"));

  private static final List<DateTimeFormatter> FORMATS_DATE =
      List.of(
          formatDate("d/M/uuuu"),
          formatDate("d-M-uuuu"),
          formatDate("d.M.uuuu"),
          formatDate("uuuu-M-d"));

  private static final Pattern MILLIERS = Pattern.compile("\\d{1,3}([.,]\\d{3})+");
  private static final Pattern DECIMALES_NULLES = Pattern.compile("\\d+[.,]0{1,2}");
  private static final Pattern ENTIER = Pattern.compile("\\d+");

  private CahierCsv() {}

  /** Ligne de versement telle qu'écrite dans le fichier ; {@code numero} = ligne du fichier. */
  public record Ligne(int numero, String telephone, String date, String montant, String note) {}

  /** Fichier inexploitable dans son ensemble (vide, trop gros, en-tête incomplet…). */
  public static final class CahierIllisible extends RuntimeException {
    public CahierIllisible(String message) {
      super(message);
    }
  }

  /**
   * Lignes de versement du fichier, dans l'ordre, lignes vides ignorées.
   *
   * @throws CahierIllisible fichier vide, trop gros, sans les colonnes obligatoires ou trop long
   */
  public static List<Ligne> lire(byte[] octets) {
    if (octets == null || octets.length == 0) {
      throw new CahierIllisible("Le fichier est vide");
    }
    if (octets.length > OCTETS_MAX) {
      throw new CahierIllisible("Le fichier dépasse 1 Mo : découpez-le en plusieurs imports");
    }
    String[] physiques = texte(octets).split("\\r\\n|\\n|\\r", -1);
    int iEntete = premiereLigneNonVide(physiques);
    if (iEntete < 0) {
      throw new CahierIllisible("Le fichier est vide");
    }
    char separateur = separateur(physiques[iEntete]);
    int[] index = colonnes(champs(physiques[iEntete], separateur));

    List<Ligne> lignes = new ArrayList<>();
    for (int i = iEntete + 1; i < physiques.length; i++) {
      if (physiques[i].isBlank()) {
        continue;
      }
      if (lignes.size() == LIGNES_MAX) {
        throw new CahierIllisible(
            "Le fichier dépasse " + LIGNES_MAX + " lignes : découpez-le en plusieurs imports");
      }
      List<String> c = champs(physiques[i], separateur);
      lignes.add(
          new Ligne(
              i + 1,
              champ(c, index[0]),
              champ(c, index[1]),
              champ(c, index[2]),
              champ(c, index[3])));
    }
    if (lignes.isEmpty()) {
      throw new CahierIllisible("Le fichier ne contient aucune ligne de versement");
    }
    return lignes;
  }

  /**
   * Chiffres d'un numéro (espaces, points, tirets, « + » retirés ; « 00 » initial retiré), ou
   * chaîne vide si le numéro contient autre chose.
   */
  public static String chiffres(String telephone) {
    String brut = telephone.replaceAll("[\\s.\\-()/\\u00A0\\u202F]", "");
    if (brut.startsWith("+")) {
      brut = brut.substring(1);
    } else if (brut.startsWith("00")) {
      brut = brut.substring(2);
    }
    return ENTIER.matcher(brut).matches() ? brut : "";
  }

  /** Date d'une ligne, ou vide si illisible. Années sur 4 chiffres seulement. */
  public static Optional<LocalDate> date(String valeur) {
    String v = valeur.trim();
    for (DateTimeFormatter format : FORMATS_DATE) {
      try {
        return Optional.of(LocalDate.parse(v, format));
      } catch (DateTimeParseException ignore) {
        // format suivant
      }
    }
    return Optional.empty();
  }

  /**
   * Montant en francs entiers strictement positif, ou vide. « 1 000 », « 1.000 », « 1000,00 » et «
   * 1000 F » valent 1000 ; « 1000,50 », « 0 » ou « -5 » sont refusés.
   */
  public static Optional<BigDecimal> montant(String valeur) {
    String v =
        valeur
            .replaceAll("[\\s\\u00A0\\u202F]", "")
            .toUpperCase(Locale.ROOT)
            .replaceAll("(FCFA|CFA|F)$", "");
    String entier;
    if (ENTIER.matcher(v).matches()) {
      entier = v;
    } else if (MILLIERS.matcher(v).matches()) {
      entier = v.replaceAll("[.,]", "");
    } else if (DECIMALES_NULLES.matcher(v).matches()) {
      entier = v.substring(0, Math.max(v.indexOf('.'), v.indexOf(',')));
    } else {
      return Optional.empty();
    }
    BigDecimal montant = new BigDecimal(entier);
    if (montant.signum() <= 0 || montant.compareTo(MONTANT_MAX) > 0) {
      return Optional.empty();
    }
    return Optional.of(montant);
  }

  // ─── Lecture ─────────────────────────────────────────────────────────────

  /** UTF-8 (BOM retiré) si le fichier en est, sinon Windows-1252 (tableur Windows). */
  private static String texte(byte[] octets) {
    String texte;
    try {
      texte =
          StandardCharsets.UTF_8
              .newDecoder()
              .onMalformedInput(CodingErrorAction.REPORT)
              .onUnmappableCharacter(CodingErrorAction.REPORT)
              .decode(ByteBuffer.wrap(octets))
              .toString();
    } catch (CharacterCodingException pasUtf8) {
      texte = new String(octets, Charset.forName("windows-1252"));
    }
    return texte.startsWith("\uFEFF") ? texte.substring(1) : texte;
  }

  private static int premiereLigneNonVide(String[] lignes) {
    for (int i = 0; i < lignes.length; i++) {
      if (!lignes[i].isBlank()) {
        return i;
      }
    }
    return -1;
  }

  private static char separateur(String entete) {
    if (entete.indexOf(';') >= 0) {
      return ';';
    }
    if (entete.indexOf('\t') >= 0) {
      return '\t';
    }
    return ',';
  }

  /** Index des colonnes telephone, date, montant, note (-1 : note absente). */
  private static int[] colonnes(List<String> entete) {
    int[] index = {-1, -1, -1, -1};
    List<String> ordre = List.of("telephone", "date", "montant", "note");
    for (int i = 0; i < entete.size(); i++) {
      String nom = COLONNES.get(normaliser(entete.get(i)));
      if (nom != null && index[ordre.indexOf(nom)] < 0) {
        index[ordre.indexOf(nom)] = i;
      }
    }
    List<String> manquantes = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      if (index[i] < 0) {
        manquantes.add(ordre.get(i));
      }
    }
    if (!manquantes.isEmpty()) {
      throw new CahierIllisible(
          "En-tête incomplet : colonnes "
              + String.join(", ", manquantes)
              + " introuvables (attendu : telephone;date;montant;note)");
    }
    return index;
  }

  /** Nom de colonne sans accents, espaces ni majuscules (« Téléphone » → « telephone »). */
  private static String normaliser(String nom) {
    return Normalizer.normalize(nom, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .replaceAll("[^A-Za-z]", "")
        .toLowerCase(Locale.ROOT);
  }

  /** Champs d'une ligne ; guillemets doubles et {@code ""} échappé gérés. */
  private static List<String> champs(String ligne, char separateur) {
    List<String> champs = new ArrayList<>();
    StringBuilder courant = new StringBuilder();
    boolean entreGuillemets = false;
    for (int i = 0; i < ligne.length(); i++) {
      char c = ligne.charAt(i);
      if (entreGuillemets) {
        if (c == '"' && i + 1 < ligne.length() && ligne.charAt(i + 1) == '"') {
          courant.append('"');
          i++;
        } else if (c == '"') {
          entreGuillemets = false;
        } else {
          courant.append(c);
        }
      } else if (c == '"') {
        entreGuillemets = true;
      } else if (c == separateur) {
        champs.add(courant.toString().trim());
        courant.setLength(0);
      } else {
        courant.append(c);
      }
    }
    champs.add(courant.toString().trim());
    return champs;
  }

  private static String champ(List<String> champs, int index) {
    return index >= 0 && index < champs.size() ? champs.get(index) : "";
  }

  private static DateTimeFormatter formatDate(String motif) {
    return DateTimeFormatter.ofPattern(motif, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
  }
}
