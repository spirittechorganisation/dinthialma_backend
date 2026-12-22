package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.service.impl.JournalEnvoisImpl;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois.Trace;
import com.africa.dinthialma_backend.support.Fixtures;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("JournalEnvoisImpl – journal des envois WhatsApp / SMS (B59, R6)")
class JournalEnvoisImplTest {

  @Mock private EnvoiMessageRepository repository;
  @Mock private UserRepository userRepository;
  @Mock private PlatformTransactionManager transactionManager;
  private JournalEnvoisImpl journal;

  @BeforeEach
  void preparer() {
    journal = new JournalEnvoisImpl(repository, userRepository, transactionManager);
  }

  private EnvoiMessage enregistre() {
    ArgumentCaptor<EnvoiMessage> ligne = ArgumentCaptor.forClass(EnvoiMessage.class);
    verify(repository).save(ligne.capture());
    return ligne.getValue();
  }

  @Test
  @DisplayName("essai enregistré avec son destinataire, retrouvé par son numéro (jamais stocké)")
  void destinataireConnu() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    User user = Fixtures.user("Awa");
    when(userRepository.findByPhone(user.getPhone())).thenReturn(Optional.of(user));

    journal.enregistrer(
        new Trace(
            CanalEnvoi.WHATSAPP,
            CategorieWhatsapp.OTP,
            TypeMessage.OTP,
            user.getPhone(),
            StatutEnvoi.ENVOYE,
            null,
            420));

    EnvoiMessage ligne = enregistre();
    assertThat(ligne.getUser()).isSameAs(user);
    assertThat(ligne.getCanal()).isEqualTo(CanalEnvoi.WHATSAPP);
    assertThat(ligne.getFamille()).isEqualTo(CategorieWhatsapp.OTP);
    assertThat(ligne.getType()).isEqualTo(TypeMessage.OTP);
    assertThat(ligne.getStatut()).isEqualTo(StatutEnvoi.ENVOYE);
    assertThat(ligne.getDureeMs()).isEqualTo(420);
    assertThat(ligne.getErreur()).isNull();
  }

  @Test
  @DisplayName("numéro inconnu ou absent : ligne sans destinataire ; erreur tronquée à 200")
  void destinataireInconnu() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(userRepository.findByPhone("221700000000")).thenReturn(Optional.empty());

    journal.enregistrer(
        new Trace(
            CanalEnvoi.SMS,
            null,
            TypeMessage.LIBRE,
            "221700000000",
            StatutEnvoi.ECHEC,
            "x".repeat(250),
            12));
    EnvoiMessage ligne = enregistre();
    assertThat(ligne.getUser()).isNull();
    assertThat(ligne.getErreur()).hasSize(200);

    journal.enregistrer(
        new Trace(CanalEnvoi.SMS, null, TypeMessage.LIBRE, null, StatutEnvoi.IGNORE, "a", 0));
    verify(userRepository, never()).findByPhone(null);
  }

  @Test
  @DisplayName("base indisponible : aucune exception chez l'appelant")
  void panne() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(repository.save(any())).thenThrow(new IllegalStateException("base"));
    Trace trace =
        new Trace(
            CanalEnvoi.WHATSAPP,
            CategorieWhatsapp.JACKPOT,
            TypeMessage.JACKPOT,
            null,
            StatutEnvoi.SIMULE,
            null,
            0);

    assertThatCode(() -> journal.enregistrer(trace)).doesNotThrowAnyException();

    when(transactionManager.getTransaction(any())).thenThrow(new IllegalStateException("pool"));
    assertThatCode(() -> journal.enregistrer(trace)).doesNotThrowAnyException();
  }

  @Test
  @DisplayName("erreur : numéro ou e-mail glissé par le fournisseur masqué avant écriture")
  void erreurSansNumero() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(userRepository.findByPhone("221700000099")).thenReturn(Optional.empty());

    journal.enregistrer(
        new Trace(
            CanalEnvoi.WHATSAPP,
            CategorieWhatsapp.OTP,
            TypeMessage.OTP,
            "221700000099",
            StatutEnvoi.ECHEC,
            "404 on POST http://openwa/message/sendText/221700000099@c.us, contact +221 70 000 00 98,"
                + " numéro 221700000097, admin awa.diop@exemple.sn, ResourceAccessException",
            30));

    String erreur = enregistre().getErreur();
    assertThat(erreur)
        .doesNotContain("221700000099", "70 000 00 98", "221700000097", "awa.diop")
        .contains("@c.us", "221*******97", "a***@exemple.sn", "ResourceAccessException");
    assertThat(erreur).doesNotContainPattern("\\d{8,}");
  }

  @Test
  @DisplayName("erreur ordinaire (type d'exception) conservée telle quelle")
  void erreurOrdinaire() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    journal.enregistrer(
        new Trace(
            CanalEnvoi.SMS,
            null,
            TypeMessage.LIBRE,
            null,
            StatutEnvoi.ECHEC,
            "HttpServerErrorException",
            5));
    assertThat(enregistre().getErreur()).isEqualTo("HttpServerErrorException");
  }
}
