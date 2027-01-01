package fr.candelaresi.serelina.ui.stores

/**
 * Les tailles demandées par les stores, en pixels (dates et sources dans docs/v1/stores.md).
 *
 * [density] : les pixels d'un dp. [frame] : la phrase et le cadre autour de l'écran ; `null` : l'écran seul, en entier.
 */
internal enum class StoreFormat(val folder: String, val width: Int, val height: Int, val density: Float, val frame: Frame?) {
    IphoneMedium("app-store/iphone-moyen", 1206, 2622, 3f, PhoneFrame),
    IphoneLarge("app-store/iphone-grand", 1320, 2868, 3f, PhoneFrame),
    Ipad("app-store/ipad-13", 2752, 2064, 2f, Frame(captionHeight = 120, side = 64, bottom = 48, appWidth = 1248, oneLine = true)),
    DuoOuter("app-store/iphone-duo-exterieur", 1398, 2034, 3f, Frame(captionHeight = 112, side = 48, bottom = 24, appWidth = 466)),
    DuoInner("app-store/iphone-duo-interieur", 2007, 2853, 3f, Frame(captionHeight = 96, side = 32, bottom = 32, appWidth = 669, oneLine = true)),
    PlayPhone("google-play/telephone", 1080, 1920, 3f, Frame(captionHeight = 116, side = 42, bottom = 24, appWidth = 390)),

    /** Google ne veut pas de texte ajouté sur une tablette. */
    PlayTablet("google-play/tablette", 2560, 1440, 2f, frame = null),
    ;

    /** La place pour une liste et son détail côte à côte : tablette, iPhone Duo ouvert. */
    val isLarge = (frame?.appWidth ?: (width / density).toInt()) >= 600

    /** Dans l'ordre de la fiche. Pas la nuit en grand : presque vide. */
    val screens = StoreScreen.entries.filter { !isLarge || it != StoreScreen.Night }

    fun pressesFor(screen: StoreScreen) = screen.presses +
        screen.largePresses.filter { isLarge } +
        screen.duoPresses.filter { this == DuoInner }
}

/** En dp : la hauteur de la phrase, les marges, et la largeur de l'app dans son cadre, qui la rétrécit au besoin. [oneLine] : la phrase tient sur une ligne. */
internal class Frame(
    val captionHeight: Int,
    val side: Int,
    val bottom: Int,
    val appWidth: Int,
    private val oneLine: Boolean = false,
) {
    /** Le haut de l'app est au ras de son écran : un téléphone y met l'heure, le cadre un peu d'air. */
    val top = 12

    fun caption(text: String) = if (oneLine) text.replace('\n', ' ') else text
}

private val PhoneFrame = Frame(captionHeight = 156, side = 28, bottom = 28, appWidth = 402)
