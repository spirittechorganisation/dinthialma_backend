package com.africa.dinthialma_backend.notification.codeList;

/**
 * Canal externe d'un type de message (aiguillage, {@code notifications.sms} et {@code
 * notifications.whatsapp}). La notification dans l'application est créée dans tous les cas.
 */
public enum CanalNotification {
  SMS,
  WHATSAPP,
  /** Notification dans l'application seulement. */
  AUCUN
}
