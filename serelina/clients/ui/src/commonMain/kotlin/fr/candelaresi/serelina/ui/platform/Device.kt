package fr.candelaresi.serelina.ui.platform

/** Ce que l'app demande au téléphone ou au navigateur, en dehors de l'écran et de l'API. */
internal interface Device {
    /** Faux quand on ne peut pas ouvrir une messagerie d'ici : le bouton n'apparaît pas. */
    val canOpenMail: Boolean

    /** Ouvre la messagerie sur sa boîte de réception. */
    fun openMail()

    val canScan: Boolean

    /** Ouvre l'appareil photo jusqu'à ce qu'il lise un QR code. */
    suspend fun scanQrCode(): ScanResult

    /** Faux quand la feuille de partage n'existe pas (ordinateur) : [share] copie alors le texte. */
    val canShare: Boolean

    fun share(text: String)
}

internal sealed interface ScanResult {
    data class Found(val text: String) : ScanResult
    data object Cancelled : ScanResult

    /** L'accès à l'appareil photo a été refusé, ou il ne marche pas. */
    data object Unavailable : ScanResult
}
