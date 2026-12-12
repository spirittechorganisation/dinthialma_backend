package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.codeList.OperationFrais;
import com.africa.dinthialma_backend.paiement.codeList.PayeurFrais;
import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.dto.ModifierFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.RemiseParMoyen;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisResponse;
import com.africa.dinthialma_backend.paiement.entity.FraisMoyenPaiement;
import com.africa.dinthialma_backend.paiement.mapper.FraisPaiementMapper;
import com.africa.dinthialma_backend.paiement.repository.FraisMoyenPaiementRepository;
import com.africa.dinthialma_backend.paiement.service.impl.FraisPaiementServiceImpl;
import com.africa.dinthialma_backend.support.Fixtures;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("FraisPaiementService : référentiel des frais et montants à envoyer (B57)")
class FraisPaiementServiceImplTest {

  @Mock private FraisMoyenPaiementRepository fraisRepository;
  @Spy private FraisPaiementMapper fraisMapper = Mappers.getMapper(FraisPaiementMapper.class);
  @Mock private AccessControl accessControl;
  @Mock private AuditService auditService;
  @InjectMocks private FraisPaiementServiceImpl service;

  private FraisMoyenPaiement waveTransfert;
  private FraisMoyenPaiement orangeRetrait;
  private FraisMoyenPaiement orangeTransfert;
  private User admin;

  private static FraisMoyenPaiement frais(
      MoyenPaiement moyen, OperationFrais op, String taux, String plafond, PayeurFrais payeur) {
    return FraisMoyenPaiement.builder()
        .id(UUID.randomUUID())
        .moyen(moyen)
        .operation(op)
        .taux(new BigDecimal(taux))
        .plafond(plafond != null ? new BigDecimal(plafond) : null)
        .payePar(payeur)
        .build();
  }

  @BeforeEach
  void setUp() {
    admin = Fixtures.user("Admin");
    waveTransfert =
        frais(
            MoyenPaiement.WAVE,
            OperationFrais.TRANSFERT,
            "1.00",
            "5000",
            PayeurFrais.CELUI_QUI_ENVOIE);
    orangeRetrait =
        frais(
            MoyenPaiement.ORANGE_MONEY,
            OperationFrais.RETRAIT,
            "0.80",
            null,
            PayeurFrais.CELUI_QUI_RETIRE);
    lenient()
        .when(fraisRepository.findByMoyenAndOperationAndDeletedAtIsNull(any(), any()))
        .thenAnswer(
            i -> {
              if (i.getArgument(0) == MoyenPaiement.ORANGE_MONEY
                  && i.getArgument(1) == OperationFrais.RETRAIT) {
                return Optional.of(orangeRetrait);
              }
              if (i.getArgument(0) == MoyenPaiement.ORANGE_MONEY) {
                return Optional.of(orangeTransfert);
              }
              if (i.getArgument(0) == MoyenPaiement.WAVE
                  && i.getArgument(1) == OperationFrais.TRANSFERT) {
                return Optional.of(waveTransfert);
              }
              return Optional.empty();
            });
    orangeTransfert =
        frais(
            MoyenPaiement.ORANGE_MONEY,
            OperationFrais.TRANSFERT,
            "0.00",
            null,
            PayeurFrais.PERSONNE);
    lenient().when(fraisRepository.save(any())).thenAnswer(i -> i.getArgument(0));
  }

  @Test
  @DisplayName(
      "frais à la remise : Wave 1 % arrondi au franc supérieur et plafonné ; espèces et Orange"
          + " Money sans retenue ; montant nul ou moyen absent -> 0")
  void fraisRemise() {
    assertThat(service.fraisRemise(MoyenPaiement.WAVE, new BigDecimal("50000")))
        .isEqualByComparingTo("500");
    assertThat(service.fraisRemise(MoyenPaiement.WAVE, new BigDecimal("12345")))
        .isEqualByComparingTo("124");
    assertThat(service.fraisRemise(MoyenPaiement.WAVE, new BigDecimal("1000000")))
        .isEqualByComparingTo("5000");
    assertThat(service.fraisRemise(MoyenPaiement.ORANGE_MONEY, new BigDecimal("50000")))
        .isEqualByComparingTo("0");
    assertThat(service.fraisRemise(MoyenPaiement.CASH, new BigDecimal("50000")))
        .isEqualByComparingTo("0");
    assertThat(service.fraisRemise(null, new BigDecimal("50000"))).isEqualByComparingTo("0");
    assertThat(service.fraisRemise(MoyenPaiement.WAVE, BigDecimal.ZERO)).isEqualByComparingTo("0");
    assertThat(service.fraisRemise(MoyenPaiement.WAVE, null)).isEqualByComparingTo("0");
  }

  @Test
  @DisplayName(
      "remises par moyen pour 50 000 F : espèces 50 000 ; Wave 500 de frais, 49 500 versés ;"
          + " Orange Money 50 000 versés, retrait indicatif 400")
  void remises() {
    var r = service.remises(new BigDecimal("50000"), List.of(MoyenPaiement.values()));

    assertThat(r).extracting(x -> x.getMoyen()).containsExactly(MoyenPaiement.values());
    assertThat(r.get(0).getMontantVerse()).isEqualByComparingTo("50000");
    assertThat(r.get(1).getFrais()).isEqualByComparingTo("500");
    assertThat(r.get(1).getMontantVerse()).isEqualByComparingTo("49500");
    assertThat(r.get(1).getFraisRetraitMembre()).isEqualByComparingTo("0");
    assertThat(r.get(2).getMontantVerse()).isEqualByComparingTo("50000");
    assertThat(r.get(2).getFraisRetraitMembre()).isEqualByComparingTo("400");
    assertThat(service.remises(null, List.of(MoyenPaiement.CASH))).isEmpty();
    assertThat(service.remises(BigDecimal.TEN, null)).isEmpty();
  }

  @Test
  @DisplayName(
      "montant à envoyer : espèces et Wave = cotisation ; Orange Money + 0,8 % arrondi au franc"
          + " supérieur (5 000 → 5 040, 2 000 → 2 016, 1 999 → 2 015)")
  void montantsAEnvoyer() {
    List<MoyenPaiement> tous = List.of(MoyenPaiement.values());

    Map<MoyenPaiement, BigDecimal> m = service.montantsAEnvoyer(new BigDecimal("5000"), tous);

    assertThat(m.keySet()).containsExactly(tous.toArray(MoyenPaiement[]::new));
    assertThat(m.get(MoyenPaiement.CASH)).isEqualByComparingTo("5000");
    assertThat(m.get(MoyenPaiement.WAVE)).isEqualByComparingTo("5000");
    assertThat(m.get(MoyenPaiement.ORANGE_MONEY)).isEqualByComparingTo("5040");
    assertThat(
            service
                .montantsAEnvoyer(new BigDecimal("2000"), List.of(MoyenPaiement.ORANGE_MONEY))
                .get(MoyenPaiement.ORANGE_MONEY))
        .isEqualByComparingTo("2016");
    assertThat(
            service
                .montantsAEnvoyer(new BigDecimal("1999"), List.of(MoyenPaiement.ORANGE_MONEY))
                .get(MoyenPaiement.ORANGE_MONEY))
        .isEqualByComparingTo("2015");
    assertThat(service.montantsAEnvoyer(null, tous)).isEmpty();
    assertThat(service.montantsAEnvoyer(BigDecimal.TEN, null)).isEmpty();
  }

  @Test
  @DisplayName(
      "B58, simulation : trois moyens par défaut, somme à envoyer et somme versée pour un montant"
          + " quelconque")
  void simulationParDefaut() {
    SimulationFraisRequest request = new SimulationFraisRequest();
    request.setMontant(new BigDecimal("5000"));

    SimulationFraisResponse r = service.simuler(request);

    assertThat(r.getMontant()).isEqualByComparingTo("5000");
    assertThat(r.getMontantAEnvoyer())
        .containsOnlyKeys(MoyenPaiement.CASH, MoyenPaiement.WAVE, MoyenPaiement.ORANGE_MONEY);
    assertThat(r.getMontantAEnvoyer().get(MoyenPaiement.ORANGE_MONEY)).isEqualByComparingTo("5040");
    assertThat(r.getMontantAEnvoyer().get(MoyenPaiement.WAVE)).isEqualByComparingTo("5000");
    assertThat(r.getRemise())
        .extracting(RemiseParMoyen::getMoyen)
        .containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE, MoyenPaiement.ORANGE_MONEY);
    assertThat(r.getRemise().get(1).getFrais()).isEqualByComparingTo("50");
    assertThat(r.getRemise().get(1).getMontantVerse()).isEqualByComparingTo("4950");
    assertThat(r.getRemise().get(2).getFraisRetraitMembre()).isEqualByComparingTo("40");
  }

  @Test
  @DisplayName(
      "B58, simulation : moyens choisis, sans doublon, dans l'ordre CASH, WAVE, ORANGE_MONEY")
  void simulationMoyensChoisis() {
    SimulationFraisRequest request = new SimulationFraisRequest();
    request.setMontant(new BigDecimal("12345"));
    request.setMoyens(List.of(MoyenPaiement.WAVE, MoyenPaiement.CASH, MoyenPaiement.WAVE));

    SimulationFraisResponse r = service.simuler(request);

    assertThat(r.getMontantAEnvoyer()).containsOnlyKeys(MoyenPaiement.CASH, MoyenPaiement.WAVE);
    assertThat(r.getRemise())
        .extracting(RemiseParMoyen::getMoyen)
        .containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE);
    assertThat(r.getRemise().get(1).getFrais()).isEqualByComparingTo("124");
  }

  @Test
  @DisplayName("plafond appliqué aux frais calculés")
  void plafond() {
    orangeRetrait.setPlafond(new BigDecimal("25"));
    assertThat(
            service
                .montantsAEnvoyer(new BigDecimal("5000"), List.of(MoyenPaiement.ORANGE_MONEY))
                .get(MoyenPaiement.ORANGE_MONEY))
        .isEqualByComparingTo("5025");
  }

  @Test
  @DisplayName("lecture : toutes les lignes du référentiel")
  void lister() {
    when(fraisRepository.findByDeletedAtIsNullOrderByMoyenAscOperationAsc())
        .thenReturn(List.of(waveTransfert, orangeRetrait));

    List<FraisMoyenPaiementResponse> frais = service.lister();

    assertThat(frais).hasSize(2);
    assertThat(frais.get(0).getPlafond()).isEqualByComparingTo("5000");
    assertThat(frais.get(1).getPayePar()).isEqualTo(PayeurFrais.CELUI_QUI_RETIRE);
  }

  @Test
  @DisplayName(
      "modification SUPER_ADMIN : taux et plafond audités ; inchangés = pas d'audit ; inconnu 404")
  void modifier() throws Exception {
    when(accessControl.exigerUnRole("kc", UserRole.SUPER_ADMIN)).thenReturn(admin);
    when(fraisRepository.findByIdAndDeletedAtIsNull(orangeRetrait.getId()))
        .thenReturn(Optional.of(orangeRetrait));
    ModifierFraisRequest r = new ModifierFraisRequest();
    r.setTaux(new BigDecimal("1.00"));
    r.setPlafond(new BigDecimal("2000"));

    FraisMoyenPaiementResponse reponse = service.modifier("kc", orangeRetrait.getId(), r);

    assertThat(reponse.getTaux()).isEqualByComparingTo("1.00");
    assertThat(reponse.getPlafond()).isEqualByComparingTo("2000");
    verify(auditService)
        .log(admin, "frais_moyens_paiement", orangeRetrait.getId(), "taux", "0.80", "1.00");
    verify(auditService)
        .log(admin, "frais_moyens_paiement", orangeRetrait.getId(), "plafond", null, "2000");

    ModifierFraisRequest identique = new ModifierFraisRequest();
    identique.setTaux(new BigDecimal("1.0"));
    identique.setPlafond(new BigDecimal("2000.00"));
    service.modifier("kc", orangeRetrait.getId(), identique);
    verify(auditService, never())
        .log(any(), anyString(), any(), eq("taux"), eq("1.00"), anyString());

    ModifierFraisRequest sansPlafond = new ModifierFraisRequest();
    sansPlafond.setTaux(new BigDecimal("1.00"));
    service.modifier("kc", orangeRetrait.getId(), sansPlafond);
    assertThat(orangeRetrait.getPlafond()).isNull();

    UUID inconnu = UUID.randomUUID();
    when(fraisRepository.findByIdAndDeletedAtIsNull(inconnu)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.modifier("kc", inconnu, r))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  @DisplayName("modification refusée hors SUPER_ADMIN")
  void refus() throws Exception {
    when(accessControl.exigerUnRole("autre", UserRole.SUPER_ADMIN))
        .thenThrow(new ForbiddenException("interdit"));
    assertThatThrownBy(
            () -> service.modifier("autre", orangeRetrait.getId(), new ModifierFraisRequest()))
        .isInstanceOf(ForbiddenException.class);
    verify(fraisRepository, never()).save(any());
  }
}
