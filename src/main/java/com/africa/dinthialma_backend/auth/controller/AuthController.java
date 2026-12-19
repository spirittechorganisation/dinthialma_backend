package com.africa.dinthialma_backend.auth.controller;

import com.africa.dinthialma_backend.auth.dto.LoginRequest;
import com.africa.dinthialma_backend.auth.dto.LoginResponse;
import com.africa.dinthialma_backend.auth.dto.LogoutRequest;
import com.africa.dinthialma_backend.auth.dto.PinLoginRequest;
import com.africa.dinthialma_backend.auth.dto.PinResetRequest;
import com.africa.dinthialma_backend.auth.dto.PinSetupRequest;
import com.africa.dinthialma_backend.auth.dto.PinSetupResponse;
import com.africa.dinthialma_backend.auth.dto.RefreshTokenRequest;
import com.africa.dinthialma_backend.auth.dto.RegisterCompleteRequest;
import com.africa.dinthialma_backend.auth.dto.RegisterResponse;
import com.africa.dinthialma_backend.auth.dto.ResetPasswordByPhoneRequest;
import com.africa.dinthialma_backend.auth.dto.SendOtpRequest;
import com.africa.dinthialma_backend.auth.dto.VerifyOtpRequest;
import com.africa.dinthialma_backend.auth.service.interfaces.InscriptionService;
import com.africa.dinthialma_backend.auth.service.interfaces.KeycloakAuthService;
import com.africa.dinthialma_backend.auth.service.interfaces.LoginService;
import com.africa.dinthialma_backend.auth.service.interfaces.PasswordResetService;
import com.africa.dinthialma_backend.auth.service.interfaces.PinService;
import com.africa.dinthialma_backend.auth.service.interfaces.RegistrationService;
import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Contrôleur d'authentification – inscription, connexion, déconnexion, reset, PIN. */
@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Authentification et gestion du compte utilisateur")
public class AuthController {

  private final LoginService loginService;
  private final KeycloakAuthService keycloakAuthService;
  private final RegistrationService registrationService;
  private final InscriptionService inscriptionService;
  private final PasswordResetService passwordResetService;
  private final PinService pinService;
  private final RequestHeaderParser requestHeaderParser;

  // ─── Connexion ────────────────────────────────────────────────────

  @PostMapping("/login")
  @Operation(
      summary = "Connexion par téléphone ou email + mot de passe",
      description =
          "L'identifiant peut être le numéro de téléphone (avec ou sans +) ou l'adresse email.\n\n"
              + "**Compte PRE_ENROLLED** : si l'utilisateur a été ajouté à une tontine par un"
              + " gestionnaire avant de s'inscrire, la connexion retourne HTTP 403 avec un message"
              + " invitant à s'inscrire sur l'application.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Connexion réussie – tokens JWT retournés",
        content = @Content(schema = @Schema(implementation = LoginResponse.class))),
    @ApiResponse(responseCode = "401", description = "Identifiants incorrects"),
    @ApiResponse(
        responseCode = "403",
        description = "Compte désactivé ou compte PRE_ENROLLED non encore activé"),
  })
  public ResponseEntity<CustomResponse> login(@RequestBody @Valid LoginRequest request)
      throws CustomException {
    LoginResponse tokens = loginService.login(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_LOGIN_SUCCESS,
            tokens));
  }

  // ─── Refresh token ────────────────────────────────────────────────

  @PostMapping("/refresh")
  @Operation(
      summary = "Rafraîchir les tokens JWT",
      description =
          "Échange un refresh_token Keycloak valide (normal ou hors ligne, B53) contre de nouveaux"
              + " tokens JWT. Si ce jeton est celui de la session d'un appareil, la session reçoit"
              + " le nouveau (rotation) : le PIN rejoue toujours le jeton valide.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Nouveaux tokens retournés",
        content = @Content(schema = @Schema(implementation = LoginResponse.class))),
    @ApiResponse(responseCode = "401", description = "Refresh token invalide ou expiré"),
  })
  public ResponseEntity<CustomResponse> refresh(@RequestBody @Valid RefreshTokenRequest request)
      throws CustomException {
    LoginResponse tokens = loginService.rafraichir(request.getRefreshToken());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            "Token rafraîchi avec succès",
            tokens));
  }

  // ─── Déconnexion ──────────────────────────────────────────────────

  @PostMapping("/logout")
  @Operation(
      summary = "Déconnexion – invalide la session Keycloak et supprime la session PIN",
      description =
          "Révoque le refresh token côté Keycloak et supprime la session PIN en base."
              + " `appareilId` (B53) : seule la session de cet appareil est supprimée et son jeton"
              + " hors ligne révoqué chez Keycloak. Sinon `clientType` ; si absent, toutes les"
              + " sessions de l'utilisateur sont supprimées (déconnexion totale de tous les"
              + " appareils). La « déconnexion douce » (retour à l'écran PIN) n'appelle pas cet"
              + " endpoint : le front oublie seulement le jeton d'accès.")
  @ApiResponse(responseCode = "200", description = "Déconnexion réussie")
  public ResponseEntity<CustomResponse> logout(@RequestBody @Valid LogoutRequest request)
      throws CustomException {
    keycloakAuthService.logout(request.getRefreshToken());
    loginService.logout(
        request.getRefreshToken(), request.getClientType(), request.getAppareilId());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_LOGOUT_SUCCESS,
            null));
  }

  // ─── Inscription ──────────────────────────────────────────────────

  @PostMapping("/register/send-otp")
  @Operation(
      summary = "Étape 1/3 – Envoyer un OTP par SMS",
      description =
          "Envoie un code OTP au numéro fourni.\n\n"
              + "- Numéro inconnu → nouveau compte.\n"
              + "- Numéro **PRE_ENROLLED** (ajouté à une tontine par un gestionnaire) → OTP envoyé"
              + " pour activer le compte. HTTP 200 dans les deux cas.\n"
              + "- Numéro déjà inscrit (ACTIVE) → HTTP 409.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "OTP envoyé"),
    @ApiResponse(responseCode = "409", description = "Téléphone déjà utilisé par un compte ACTIVE"),
  })
  public ResponseEntity<CustomResponse> sendOtp(@RequestBody @Valid SendOtpRequest request)
      throws CustomException {
    registrationService.sendOtp(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_SENT,
            null));
  }

  @PostMapping("/register/verify-otp")
  @Operation(summary = "Étape 2/3 – Vérifier l'OTP reçu par SMS")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "OTP vérifié"),
    @ApiResponse(responseCode = "400", description = "OTP invalide ou expiré"),
  })
  public ResponseEntity<CustomResponse> verifyOtp(@RequestBody @Valid VerifyOtpRequest request)
      throws CustomException {
    registrationService.verifyOtp(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_VERIFIED,
            null));
  }

  @PostMapping("/register/complete")
  @Operation(
      summary = "Étape 3/3 – Finaliser l'inscription",
      description =
          "Crée le compte Keycloak et finalise l'enregistrement local.\n\n"
              + "**Cas PRE_ENROLLED** : si le numéro appartient à un compte pré-inscrit par un"
              + " gestionnaire de tontine, cette étape **active** le compte existant (keycloakId,"
              + " firstName, lastName mis à jour, statut → ACTIVE, rôles USER + MEMBER attribués)."
              + " Les memberships tontine déjà créés sont conservés.\n\n"
              + "**Connexion automatique** : si `clientType` (WEB/MOBILE) est fourni, la réponse"
              + " contient aussi `access_token`, `refresh_token`, `expires_in` et"
              + " `pin_configured` (false), comme `/login` : l'app enchaîne directement sur la"
              + " création du code secret. Si la connexion échoue, l'inscription reste réussie et"
              + " ces champs sont absents.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Compte créé (nouveau) ou activé (PRE_ENROLLED)",
        content = @Content(schema = @Schema(implementation = RegisterResponse.class))),
    @ApiResponse(responseCode = "400", description = "OTP non vérifié ou données invalides"),
    @ApiResponse(responseCode = "409", description = "Téléphone déjà utilisé par un compte ACTIVE"),
  })
  public ResponseEntity<CustomResponse> completeRegistration(
      @RequestBody @Valid RegisterCompleteRequest request) throws CustomException {
    RegisterResponse response = inscriptionService.finaliserInscription(request);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new CustomResponse(
                Constants.Message.SUCCESS_BODY,
                Constants.Status.CREATED,
                ResponseMessageConstants.AUTH_REGISTER_SUCCESS,
                response));
  }

  // ─── Mot de passe oublié ──────────────────────────────────────────

  @PostMapping("/forgot-password/send-otp")
  @Operation(
      summary = "Reset mot de passe 1/3 – Envoyer OTP par SMS",
      description = "Anti-énumération : répond toujours HTTP 200, même si le numéro est inconnu.")
  @ApiResponse(responseCode = "200", description = "OTP envoyé (même réponse si numéro inconnu)")
  public ResponseEntity<CustomResponse> sendForgotPasswordOtp(
      @RequestBody @Valid SendOtpRequest request) throws CustomException {
    passwordResetService.sendForgotPasswordOtp(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_SENT,
            null));
  }

  @PostMapping("/forgot-password/verify-otp")
  @Operation(summary = "Reset mot de passe 2/3 – Vérifier l'OTP")
  @ApiResponse(responseCode = "200", description = "OTP vérifié")
  public ResponseEntity<CustomResponse> verifyForgotPasswordOtp(
      @RequestBody @Valid VerifyOtpRequest request) throws CustomException {
    passwordResetService.verifyForgotPasswordOtp(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_VERIFIED,
            null));
  }

  @PostMapping("/forgot-password/reset")
  @Operation(summary = "Reset mot de passe 3/3 – Choisir un nouveau mot de passe")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Mot de passe réinitialisé"),
    @ApiResponse(responseCode = "400", description = "OTP invalide ou expiré"),
  })
  public ResponseEntity<CustomResponse> resetPasswordByPhone(
      @RequestBody @Valid ResetPasswordByPhoneRequest request) throws CustomException {
    passwordResetService.resetPassword(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_PASSWORD_RESET_SUCCESS,
            null));
  }

  // ─── PIN – Configuration ──────────────────────────────────────────

  @PostMapping("/pin/setup")
  @Operation(
      summary = "Configurer le code PIN",
      description =
          "Accessible uniquement après connexion complète (JWT requis).\n\n"
              + "**B53** : avec `motDePasse`, `appareilId` et `clientType`, l'appareil devient de"
              + " confiance (jeton hors ligne Keycloak, chiffré en base) : le PIN y suffit ensuite"
              + " pendant des mois, sans dépendre de SSO Session Idle. Réponse `{confiance}`.\n\n"
              + "**B55** : quand `confiance` = true, la réponse porte aussi les jetons de la"
              + " nouvelle session hors ligne (`access_token`, `refresh_token`, `expires_in`,"
              + " `refresh_expires_in`, `token_type`, `session_state`, `scope`, mêmes noms que"
              + " `/login-pin`) : le front les garde à la place de ceux de la connexion, sans"
              + " reconnexion par PIN. Absents sinon."
              + " Mot de passe faux → 401 `INVALID_CREDENTIALS` (PIN non enregistré). SUPER_ADMIN :"
              + " jamais de session de confiance.",
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Code PIN configuré"),
    @ApiResponse(responseCode = "400", description = "PIN invalide ou confirmation incorrecte"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou invalide"),
  })
  public ResponseEntity<CustomResponse> setupPin(
      @RequestBody @Valid PinSetupRequest request, HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = requestHeaderParser.extractKeycloakId(httpRequest);
    PinSetupResponse response = pinService.setupPin(keycloakId, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_PIN_SETUP_SUCCESS,
            response));
  }

  // ─── PIN – Connexion rapide ───────────────────────────────────────

  @PostMapping("/login-pin")
  @Operation(
      summary = "Connexion rapide par code PIN (WEB + MOBILE)",
      description =
          "Pré-requis : PIN configuré et session active existante (connexion mot de passe préalable).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Connexion PIN réussie – tokens JWT",
        content = @Content(schema = @Schema(implementation = LoginResponse.class))),
    @ApiResponse(responseCode = "400", description = "PIN non configuré"),
    @ApiResponse(responseCode = "401", description = "PIN incorrect ou session expirée"),
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable"),
    @ApiResponse(responseCode = "429", description = "PIN verrouillé (trop de tentatives)"),
  })
  public ResponseEntity<CustomResponse> loginWithPin(@RequestBody @Valid PinLoginRequest request)
      throws CustomException {
    LoginResponse tokens = pinService.loginWithPin(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_PIN_LOGIN_SUCCESS,
            tokens));
  }

  // ─── PIN – Reset ─────────────────────────────────────────────────

  @PostMapping("/pin/reset/send-otp")
  @Operation(
      summary = "Reset PIN 1/3 – Envoyer un OTP par SMS",
      description = "Anti-énumération : répond toujours HTTP 200.")
  @ApiResponse(responseCode = "200", description = "OTP envoyé")
  public ResponseEntity<CustomResponse> sendResetPinOtp(@RequestBody @Valid SendOtpRequest request)
      throws CustomException {
    pinService.sendResetPinOtp(request.getPhone());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_SENT,
            null));
  }

  @PostMapping("/pin/reset/verify-otp")
  @Operation(summary = "Reset PIN 2/3 – Vérifier l'OTP")
  @ApiResponse(responseCode = "200", description = "OTP vérifié")
  public ResponseEntity<CustomResponse> verifyResetPinOtp(
      @RequestBody @Valid VerifyOtpRequest request) throws CustomException {
    pinService.verifyResetPinOtp(request.getPhone(), request.getCode());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_OTP_VERIFIED,
            null));
  }

  @PostMapping("/pin/reset")
  @Operation(summary = "Reset PIN 3/3 – Choisir un nouveau code PIN")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Code PIN réinitialisé"),
    @ApiResponse(
        responseCode = "400",
        description = "OTP invalide, PIN faible ou confirmation incorrecte"),
  })
  public ResponseEntity<CustomResponse> resetPin(@RequestBody @Valid PinResetRequest request)
      throws CustomException {
    pinService.resetPin(request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.AUTH_PIN_RESET_SUCCESS,
            null));
  }
}
