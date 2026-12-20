package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.notification.codeList.CanalRappel;
import com.africa.dinthialma_backend.notification.codeList.NatureRappel;
import com.africa.dinthialma_backend.notification.codeList.StatutRappel;
import com.africa.dinthialma_backend.notification.repository.RappelEnvoyeRepository;
import com.africa.dinthialma_backend.notification.service.JournalRappels;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("JournalRappels – anti-doublon des rappels (B26)")
class JournalRappelsTest {

  @Mock private RappelEnvoyeRepository repository;
  @InjectMocks private JournalRappels journal;

  @Test
  @DisplayName("première réservation : ligne insérée, envoi à faire")
  void premiere() {
    UUID echeance = UUID.randomUUID();
    UUID user = UUID.randomUUID();
    when(repository.reserver(any(), eq(echeance), eq(user), eq("VEILLE"), eq("WHATSAPP"), any()))
        .thenReturn(1);

    assertThat(journal.reserver(echeance, user, NatureRappel.VEILLE, CanalRappel.WHATSAPP))
        .isTrue();
    verify(repository).reserver(any(), eq(echeance), eq(user), eq("VEILLE"), eq("WHATSAPP"), any());
  }

  @Test
  @DisplayName("doublon (ON CONFLICT DO NOTHING) : envoi déjà fait, aucune exception")
  void doublon() {
    when(repository.reserver(any(), any(), any(), any(), any(), any())).thenReturn(0);

    assertThat(
            journal.reserver(
                UUID.randomUUID(),
                UUID.randomUUID(),
                NatureRappel.HEURES_AVANT,
                CanalRappel.IN_APP))
        .isFalse();
  }

  @Test
  @DisplayName("B59, R7 : issue d'un essai : réussi = ENVOYE, échoué = ECHEC (retenté ensuite)")
  void terminer() {
    UUID echeance = UUID.randomUUID();
    UUID user = UUID.randomUUID();

    journal.terminer(echeance, user, NatureRappel.VEILLE, CanalRappel.WHATSAPP, false);
    journal.terminer(echeance, user, NatureRappel.HEURES_AVANT, CanalRappel.WHATSAPP, true);

    verify(repository)
        .terminer(
            eq(echeance),
            eq(user),
            eq(NatureRappel.VEILLE),
            eq(CanalRappel.WHATSAPP),
            eq(StatutRappel.ECHEC),
            any());
    verify(repository)
        .terminer(
            eq(echeance),
            eq(user),
            eq(NatureRappel.HEURES_AVANT),
            eq(CanalRappel.WHATSAPP),
            eq(StatutRappel.ENVOYE),
            any());
  }
}
