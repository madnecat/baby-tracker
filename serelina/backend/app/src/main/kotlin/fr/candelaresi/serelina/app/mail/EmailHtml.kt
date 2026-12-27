package fr.candelaresi.serelina.app.mail

/**
 * La mise en page HTML des e-mails, commune aux trois (docs/v1/emails.md, B-118 ; maquette
 * `design/canvas/HF-Emails.dc.html`).
 *
 * Une messagerie n'est pas un navigateur : tableaux et styles en ligne, parce que certaines ignorent
 * `<style>`. Le `<style>` ne porte que le confort : le mode sombre et la largeur du bouton sur ordinateur.
 * Une seule image, le bandeau, jointe à l'e-mail ([BANNER_CID]) : rien n'est téléchargé, donc rien qui
 * puisse servir de pisteur. Bloquée, elle laisse place au mot « Serelina ».
 */
internal object EmailHtml {
    /** L'identifiant du bandeau dans l'e-mail ; [SmtpEmailSender] joint l'image sous ce nom. */
    const val BANNER_CID = "banner@serelina"

    private const val CREAM = "#F7F3EC"
    private const val INDIGO = "#1A1D3A"
    private const val BLUE = "#3B5A7A"
    private const val SAND = "#E6C48E"
    private const val MUTED_ON_DARK = "#AAA8AE"
    private const val FONT = "font-family:Helvetica,Arial,sans-serif"

    fun render(subject: String, body: EmailBody): String {
        val link = escape(body.link)
        val fallback = when (body.language) {
            EmailLanguage.FR -> "Le bouton ne marche pas\u00A0? Ouvrir ce lien\u00A0:"
            EmailLanguage.EN -> "Button not working? Open this link:"
        }
        val before = (listOf(body.greeting) + body.paragraphs).joinToString("\n") { paragraph(it) }
        val after = body.validity?.let { paragraph(it) }.orEmpty()
        return """
            |<!DOCTYPE html>
            |<html lang="${body.language.code}">
            |<head>
            |<meta charset="utf-8">
            |<meta name="viewport" content="width=device-width, initial-scale=1">
            |<meta name="color-scheme" content="light dark">
            |<meta name="supported-color-schemes" content="light dark">
            |<title>${escape(subject)}</title>
            |<style>
            |:root { color-scheme: light dark; }
            |@media (min-width: 520px) { .button { width: 280px !important; } }
            |@media (prefers-color-scheme: dark) {
            |  .page { background-color: $INDIGO !important; }
            |  .text { color: $CREAM !important; }
            |  .muted { color: $MUTED_ON_DARK !important; }
            |  .banner, .line { border-color: $BLUE !important; }
            |  .primary { background-color: $CREAM !important; }
            |  .primary a { color: $INDIGO !important; }
            |  .secondary { border-color: $CREAM !important; }
            |  .secondary a { color: $CREAM !important; }
            |}
            |</style>
            |</head>
            |<body class="page" style="margin:0;padding:0;background-color:$CREAM">
            |<div style="display:none;mso-hide:all;max-height:0;overflow:hidden">${escape(body.preview)}${"&#847;&zwnj;&nbsp;".repeat(PREVIEW_PADDING)}</div>
            |<table role="presentation" class="page" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:$CREAM"><tr><td align="center">
            |<!--[if mso]><table role="presentation" width="480" cellpadding="0" cellspacing="0" border="0"><tr><td><![endif]-->
            |<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:480px">
            |<tr><td class="banner" align="center" bgcolor="$INDIGO" style="background-color:$INDIGO;border-bottom:1px solid $INDIGO;$FONT;font-size:20px;line-height:1.5;letter-spacing:0.3em;color:$CREAM"><img src="cid:$BANNER_CID" alt="Serelina" width="480" style="display:block;width:100%;height:auto;border:0"></td></tr>
            |<tr><td align="left" style="padding:26px 24px 40px;$FONT">
            |$before
            |${button(body, link)}
            |$after
            |<p class="muted" style="margin:0 0 18px;font-size:14px;line-height:1.5;color:$BLUE">${escape(body.notYou)}</p>
            |<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"><tr><td class="line" style="padding-top:14px;border-top:1px solid $SAND;$FONT">
            |<p class="muted" style="margin:0 0 4px;font-size:13px;line-height:1.5;color:$BLUE">$fallback</p>
            |<p style="margin:0;font-size:13px;line-height:1.45;word-break:break-all"><a class="muted" href="$link" style="color:$BLUE;text-decoration:underline">$link</a></p>
            |</td></tr></table>
            |</td></tr>
            |</table>
            |<!--[if mso]></td></tr></table><![endif]-->
            |</td></tr></table>
            |</body>
            |</html>
        """.trimMargin()
    }

    private fun paragraph(text: String) =
        """<p class="text" style="margin:0 0 18px;font-size:16px;line-height:1.5;color:$INDIGO">${escape(text)}</p>"""

    /** Un vrai lien dans une cellule colorée : le bouton reste cliquable et lisible même sans `<style>`. */
    private fun button(body: EmailBody, link: String): String {
        val kind = if (body.secondary) "secondary" else "primary"
        val cell = if (body.secondary) "border:1.5px solid $INDIGO" else "background-color:$INDIGO"
        val color = if (body.secondary) INDIGO else CREAM
        return """<table role="presentation" class="button" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:0 0 18px;border-collapse:separate"><tr>""" +
            """<td class="$kind" align="center" style="border-radius:26px;mso-padding-alt:14px 12px;$cell">""" +
            """<a href="$link" style="display:block;padding:14px 12px;$FONT;font-size:16px;font-weight:600;line-height:24px;color:$color;text-decoration:none">${escape(body.button)}</a>""" +
            "</td></tr></table>"
    }

    /** Le prénom vient du parent : il ne doit jamais pouvoir ajouter une balise. */
    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    /** Des blancs invisibles après la ligne grise, sinon la messagerie la complète avec « Bonjour Alice ». */
    private const val PREVIEW_PADDING = 60
}
