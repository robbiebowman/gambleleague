package com.example.gambleleague.web;

import com.example.gambleleague.service.LeagueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final LeagueService leagueService;

    public HomeController(LeagueService leagueService) {
        this.leagueService = leagueService;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("leagues", leagueService.getLeagues());
        return "index";
    }
}

