package pe.sobremesa.infraestructura.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import pe.sobremesa.dominio.reglas.CalculadoraDivision;
import pe.sobremesa.dominio.reglas.ControlSaldo;
import pe.sobremesa.dominio.reglas.ParametrosNegocio;
import pe.sobremesa.dominio.reglas.PoliticaCuenta;
import pe.sobremesa.dominio.reglas.PoliticaTurno;

/** Las reglas son Java puro; aquí se crean como beans con los parámetros configurados. */
@Configuration
public class ReglasConfig {

    @Bean
    public ParametrosNegocio parametrosNegocio(SobreMesaPropiedades propiedades) {
        return propiedades.parametrosNegocio();
    }

    @Bean
    public CalculadoraDivision calculadoraDivision(ParametrosNegocio parametros) {
        return new CalculadoraDivision(parametros);
    }

    @Bean
    public ControlSaldo controlSaldo() {
        return new ControlSaldo();
    }

    @Bean
    public PoliticaCuenta politicaCuenta(ParametrosNegocio parametros) {
        return new PoliticaCuenta(parametros);
    }

    @Bean
    public PoliticaTurno politicaTurno() {
        return new PoliticaTurno();
    }

    /** Toda lectura de la hora pasa por este reloj (permite probar RN-08 y RN-11 sin esperar). */
    @Bean
    public Clock reloj() {
        return Clock.systemUTC();
    }
}
