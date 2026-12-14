package fr.candelaresi.serelina.app.http

import io.ktor.http.ContentType
import io.ktor.openapi.OpenApiInfo
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.routing.Route
import io.ktor.server.routing.openapi.OpenApiDocSource

/**
 * La description OpenAPI, générée à partir des routes et de leurs `describe { }` (api.md, décision 4 :
 * jamais écrite à la main), et sa page pour voir et essayer l'API :
 * - `/docs` : la page (Swagger UI) ;
 * - `/docs/openapi.json` : la description.
 */
fun Route.apiDocs(version: String) {
    swaggerUI("/docs") {
        info = OpenApiInfo(title = "Serelina API", version = version)
        source = OpenApiDocSource.Routing(contentType = ContentType.Application.Json)
        remotePath = "openapi.json"
    }
}
