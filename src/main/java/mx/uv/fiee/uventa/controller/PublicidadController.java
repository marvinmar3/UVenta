package mx.uv.fiee.uventa.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PublicidadController {
    @GetMapping("/anunciate")
    public String anunciate() {
        return "publicidad/anunciate";
    }
}
