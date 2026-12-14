package com.presionlab.arenacorp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

private class Glifo(val dx: Float, d: String, val lab: Boolean) { val trazo: Path = PathParser().parsePathString(d).toPath() }

/** Logo PresionLAB con los mismos trazos del lienzo (Geist 600, LAB en azul). No se cambia. */
private val glifos by lazy { listOf(
        Glifo(0f, "M80 0V710H355Q480 710 550.0 650.0Q620 590 620 484Q620 413 588.0 361.5Q556 310 497.0 283.0Q438 256 355 256H210V0ZM210 369H349Q415 369 450.5 398.0Q486 427 486 484Q486 540 450.5 568.5Q415 597 349 597H210Z", false),
        Glifo(619f, "M70 0V534H190L195 386L184 388Q196 465 229.5 499.5Q263 534 321 534H370V424H320Q279 424 252.0 412.0Q225 400 211.5 374.5Q198 349 198 308V0Z", false),
        Glifo(983f, "M301 -12Q221 -12 162.0 22.5Q103 57 71.0 120.0Q39 183 39 267Q39 351 71.0 413.5Q103 476 161.5 511.0Q220 546 298 546Q374 546 431.5 512.0Q489 478 520.0 414.0Q551 350 551 260V231H172Q176 161 210.5 125.5Q245 90 302 90Q345 90 373.5 109.5Q402 129 413 164L544 156Q522 78 457.5 33.0Q393 -12 301 -12ZM172 317H419Q415 382 382.0 413.5Q349 445 298 445Q247 445 213.5 412.0Q180 379 172 317Z", false),
        Glifo(1529f, "M287 -12Q206 -12 152.5 11.0Q99 34 71.0 75.0Q43 116 39 168L170 174Q177 132 204.0 109.0Q231 86 288 86Q333 86 356.5 100.5Q380 115 380 146Q380 164 371.5 176.0Q363 188 338.5 197.0Q314 206 267 215Q186 229 140.0 249.5Q94 270 75.5 301.0Q57 332 57 378Q57 453 114.5 499.5Q172 546 283 546Q360 546 409.5 521.5Q459 497 484.5 456.5Q510 416 514 366L384 360Q383 385 372.0 405.0Q361 425 339.0 436.5Q317 448 281 448Q236 448 212.5 430.0Q189 412 189 382Q189 361 198.5 347.0Q208 333 231.0 324.5Q254 316 294 309Q376 297 424.0 276.0Q472 255 492.5 223.5Q513 192 513 148Q513 71 451.5 29.5Q390 -12 287 -12Z", false),
        Glifo(2037f, "M70 0V534H198V0ZM68 605V719H201V605Z", false),
        Glifo(2261f, "M302 -12Q223 -12 163.5 22.5Q104 57 71.5 120.0Q39 183 39 267Q39 352 71.5 414.5Q104 477 163.5 511.5Q223 546 302 546Q381 546 440.0 511.5Q499 477 531.5 414.5Q564 352 564 267Q564 183 531.5 120.0Q499 57 440.0 22.5Q381 -12 302 -12ZM302 92Q364 92 397.5 138.0Q431 184 431 267Q431 349 397.5 395.5Q364 442 302 442Q240 442 206.0 395.5Q172 349 172 267Q172 184 206.0 138.0Q240 92 302 92Z", false),
        Glifo(2819f, "M70 0V534H186L191 384L176 390Q184 446 209.0 480.0Q234 514 270.0 530.0Q306 546 349 546Q408 546 448.5 520.0Q489 494 510.0 448.5Q531 403 531 343V0H403V302Q403 347 394.0 378.0Q385 409 364.5 425.5Q344 442 310 442Q259 442 228.5 406.0Q198 370 198 302V0Z", false),
        Glifo(3375f, "M80 0V710H210V40L139 113H547V0Z", true),
        Glifo(3946f, "M19 0 275 710H434L690 0H554L495 168H214L155 0ZM252 279H457L355 579Z", true),
        Glifo(4640f, "M80 0V710H346Q476 710 543.5 664.0Q611 618 611 518Q611 473 592.5 439.5Q574 406 538.5 387.0Q503 368 453 366L452 368Q543 365 592.0 318.5Q641 272 641 195Q641 97 573.5 48.5Q506 0 382 0ZM210 110H376Q437 110 472.5 135.0Q508 160 508 209Q508 258 473.0 284.0Q438 310 376 310H210ZM210 412H342Q406 412 442.0 436.0Q478 460 478 506Q478 554 443.0 577.0Q408 600 342 600H210Z", true),) }

@Composable fun MarcaPresionLab(alto: Dp, modifier: Modifier = Modifier) {
    val texto = Claro; val azul = Azul
    Canvas(modifier.size(alto * (5355f / 820f), alto).semantics { contentDescription = "PresionLAB" }) {
        val s = size.height / 820f
        scale(s, s, Offset.Zero) {
            translate(-40f, 760f) {
                for (g in glifos) translate(g.dx, 0f) { scale(1f, -1f, Offset.Zero) { drawPath(g.trazo, if (g.lab) azul else texto) } }
            }
        }
    }
}

