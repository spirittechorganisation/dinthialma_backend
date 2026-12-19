package com.africa.dinthialma_backend.contribution.codeList;

import io.swagger.v3.oas.annotations.media.Schema;

/** Façon dont le cahier a été repris (B41) : jamais les deux à la fois (double comptage). */
@Schema(
    description =
        "SOLDES = un solde de départ par membre (PUT /reprise) ; IMPORT = versements du cahier"
            + " importés ligne par ligne (POST /reprise/import)")
public enum ModeReprise {
  SOLDES,
  IMPORT
}
