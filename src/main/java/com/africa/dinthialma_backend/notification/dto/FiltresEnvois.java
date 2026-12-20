package com.africa.dinthialma_backend.notification.dto;

import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Filtres du journal des envois (B59, R6), tous facultatifs et cumulables.
 *
 * @param telephone numéro du destinataire (avec ou sans « + ») ; inconnu = liste vide
 * @param du premier jour inclus (heure de Dakar)
 * @param au dernier jour inclus
 */
public record FiltresEnvois(
    List<StatutEnvoi> statuts,
    CanalEnvoi canal,
    CategorieWhatsapp famille,
    UUID userId,
    String telephone,
    LocalDate du,
    LocalDate au) {}
