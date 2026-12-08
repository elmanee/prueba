package com.proyecto.servicios.config;

import com.proyecto.servicios.service.CatalogoPostalImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CatalogoPostalStartup implements ApplicationRunner {
    private final CatalogoPostalImportService importer;

    @Value("${catalogos.postal.archivo:classpath:datos/CPdescargatxt.zip}")
    private String archivoPostal;

    @Value("${catalogos.postal.importar:true}")
    private boolean importar;

    @Override
    public void run(ApplicationArguments args) {
        if (importar) importer.cargarSiHaceFalta(archivoPostal);
    }
}
