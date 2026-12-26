package fr.candelaresi.serelina.ui.platform

/** Ce que l'app demande au téléphone ou au navigateur, en dehors de l'écran et de l'API. */
internal interface Device {
    /** Les messageries à proposer. Une seule : l'ouvrir sans demander. Aucune : ne pas montrer de bouton. */
    fun mailApps(): List<MailApp>

    val canScan: Boolean

    /** Ouvre l'appareil photo jusqu'à ce qu'il lise un QR code. */
    suspend fun scanQrCode(): ScanResult

    /** Faux quand la feuille de partage n'existe pas (certains navigateurs) : prendre [copy]. */
    val canShare: Boolean

    fun share(text: String)

    fun copy(text: String)

    /** Donne [file] à la feuille de partage ; le navigateur, lui, le télécharge. Faux : pas de place pour l'écrire. */
    fun shareFile(file: DeviceFile): Boolean

    /** Efface la copie du dernier fichier partagé : elle ne doit pas survivre à la session. */
    fun forgetSharedFile() = Unit

    /** « iPhone16,1, iOS 27.2 » : pour signaler un problème. */
    val model: String

    /** « Réduire les animations », dans les réglages du système. Relu à chaque usage : on peut le changer en cours de route. */
    val reducedMotion: Boolean
}

/** Une messagerie, ou le sélecteur du système là où il en a un. [open] montre la boîte de réception. */
internal class MailApp(val name: String, val open: () -> Unit)

/** Un fichier fait par l'app, à garder ou à envoyer. */
internal class DeviceFile(val name: String, val mimeType: String, val content: ByteArray)

internal sealed interface ScanResult {
    data class Found(val text: String) : ScanResult
    data object Cancelled : ScanResult

    /** L'accès à l'appareil photo a été refusé, ou il ne marche pas. */
    data object Unavailable : ScanResult
}
