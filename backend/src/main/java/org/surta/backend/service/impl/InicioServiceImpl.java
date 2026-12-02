package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.dto.response.ClienteResponse;
import org.surta.backend.dto.response.InicioResponse;
import org.surta.backend.dto.response.InicioResponse.Pendiente;
import org.surta.backend.dto.response.InicioResponse.TipoPendiente;
import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.service.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Solo reúne lo que ya calculan los otros servicios: no tiene reglas propias. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InicioServiceImpl implements InicioService {

    private final ReporteService reporteService;
    private final CajaService cajaService;
    private final ClienteService clienteService;
    private final InventarioService inventarioService;
    private final TurnoCajaRepository turnos;

    @Value("${pos.zona:America/Bogota}")
    private String zona;

    @Override
    public InicioResponse resumen() {
        ZoneId z = ZoneId.of(zona);
        LocalDate hoy = LocalDate.now(z);
        List<ReporteDiaResponse> dias = reporteService.diario(hoy.minusDays(1), hoy);

        List<Pendiente> pendientes = new ArrayList<>();
        TurnoCajaResponse caja = null;
        if (turnos.findByCerradoEnIsNull().isEmpty()) {
            pendientes.add(new Pendiente(TipoPendiente.CAJA_CERRADA, "La caja no está abierta: no se puede vender", 1));
        } else {
            caja = cajaService.actual();
            if (caja.abiertoEn().atZone(z).toLocalDate().isBefore(hoy))
                pendientes.add(new Pendiente(TipoPendiente.CAJA_SIN_CERRAR,
                        "La caja está abierta desde el " + caja.abiertoEn().atZone(z).toLocalDate() + ": hay que cerrarla", 1));
        }

        List<ClienteResponse> atrasados = clienteService.atrasados();
        if (!atrasados.isEmpty()) {
            long deben = atrasados.stream().mapToLong(ClienteResponse::saldo).sum();
            pendientes.add(new Pendiente(TipoPendiente.FIADO_ATRASADO,
                    plural(atrasados.size(), "vecino lleva", "vecinos llevan") + " mucho sin abonar ($" + deben + " en total)",
                    atrasados.size()));
        }

        int acabando = inventarioService.alertas().size();
        if (acabando > 0)
            pendientes.add(new Pendiente(TipoPendiente.SE_ESTA_ACABANDO,
                    plural(acabando, "producto se está acabando", "productos se están acabando"), acabando));

        return new InicioResponse(hoy, dias.get(1), dias.get(0), caja, pendientes);
    }

    private static String plural(int n, String uno, String varios) {
        return n + " " + (n == 1 ? uno : varios);
    }
}
