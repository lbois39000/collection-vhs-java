package fr.collectionvhs;

import java.security.Principal;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Controller
class CataloguePages {
    private final Catalogue catalogue;

    CataloguePages(Catalogue catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping("/")
    String home(Model model, Principal principal) {
        model.addAttribute("member", principal != null);
        return "home";
    }

    @GetMapping("/Page1")
    String cover(Model model) {
        model.addAttribute("filmCount", catalogue.countFilms());
        return "cover";
    }

    @GetMapping("/Page{page:[0-9]+}")
    String slide(@PathVariable int page, Model model) {
        Catalogue.Slide slide = catalogue.slide(page);
        model.addAttribute("slide", slide);
        return slide.category() == null ? "notes" : "slide";
    }
}

@RestController
class CatalogueApi {
    private final Catalogue catalogue;

    CatalogueApi(Catalogue catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping("/api/catalogue/categories")
    List<Catalogue.Category> categories() {
        return catalogue.categories();
    }

    @GetMapping("/api/catalogue/pages/{page}")
    Catalogue.Slide page(@PathVariable int page) {
        return catalogue.slide(page);
    }

    @GetMapping("/api/antiforgery/token")
    ResponseEntity<CsrfToken> csrf(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(token);
    }
}
