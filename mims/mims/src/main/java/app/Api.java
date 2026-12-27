package app;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.*;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class Api {
    private final JdbcTemplate db;

    Api(JdbcTemplate db) {
        this.db = db;
    }

    record Material(@NotBlank String code, @NotBlank String name, @NotBlank String category, String spec,
                    @NotBlank String unit,
                    @NotNull @PositiveOrZero BigDecimal unitCost, @NotNull @PositiveOrZero BigDecimal minQty,
                    @NotNull @PositiveOrZero BigDecimal maxQty, @NotNull @PositiveOrZero BigDecimal requiredQty) {
    }

    record Equipment(@NotBlank String code, @NotBlank String name, String manufacturer, String model,
                     @PastOrPresent LocalDate purchaseDate, @PositiveOrZero BigDecimal value, String location,
                     @Pattern(regexp = "Available|In use|Under repair") @NotNull String status) {
    }

    record Txn(@NotNull Long materialId, @NotNull @Pattern(regexp = "IN|OUT") String type,
               @NotNull @Positive @Digits(integer = 9, fraction = 2) BigDecimal qty, @NotBlank String ref) {
    }

    private static final String BALANCE = "COALESCE(SUM(IF(t.type='IN',t.qty,-t.qty)),0)";

    @GetMapping("/me")
    Map<String, String> me(Authentication a) {
        return Map.of("user", a.getName(), "role", a.getAuthorities().iterator().next().getAuthority().substring(5));
    }

    @GetMapping("/materials")
    List<Map<String, Object>> materials() {
        return db.queryForList("SELECT m.*," + BALANCE + " stock FROM material m LEFT JOIN stock_txn t ON t.material_id=m.id GROUP BY m.id ORDER BY m.name");
    }

    @PostMapping("/materials")
    void add(@Valid @RequestBody Material m) {
        save(null, m);
    }

    @PutMapping("/materials/{id}")
    void edit(@PathVariable long id, @Valid @RequestBody Material m) {
        save(id, m);
    }

    private void save(Long id, Material m) {
        if (m.maxQty().compareTo(m.minQty()) < 0) throw bad("Maximum must be at least the minimum");
        var v = new ArrayList<Object>(Arrays.asList(m.code(), m.name(), m.category(), m.spec(), m.unit(), m.unitCost(), m.minQty(), m.maxQty(), m.requiredQty()));
        if (id == null)
            db.update("INSERT INTO material(code,name,category,spec,unit,unit_cost,min_qty,max_qty,required_qty) VALUES(?,?,?,?,?,?,?,?,?)", v.toArray());
        else {
            v.add(id);
            db.update("UPDATE material SET code=?,name=?,category=?,spec=?,unit=?,unit_cost=?,min_qty=?,max_qty=?,required_qty=? WHERE id=?", v.toArray());
        }
    }

    @DeleteMapping("/materials/{id}")
    void delete(@PathVariable long id) {
        db.update("DELETE FROM material WHERE id=?", id);
    }

    @GetMapping("/equipment")
    List<Map<String, Object>> equipment() {
        return db.queryForList("SELECT * FROM equipment ORDER BY code");
    }

    @PostMapping("/equipment")
    void register(@Valid @RequestBody Equipment e) {
        db.update("INSERT INTO equipment(code,name,manufacturer,model,purchase_date,value,location,status) VALUES(?,?,?,?,?,?,?,?)",
                e.code(), e.name(), e.manufacturer(), e.model(), e.purchaseDate(), e.value(), e.location(), e.status());
    }

    @GetMapping("/stock")
    List<Map<String, Object>> history() {
        return db.queryForList("SELECT DATE_FORMAT(t.created_at,'%Y-%m-%d %H:%i') time,m.name material,t.type,t.qty,t.ref,t.created_by user FROM stock_txn t JOIN material m ON m.id=t.material_id ORDER BY t.id DESC LIMIT 100");
    }

    @PostMapping("/stock")
    @Transactional
    public void move(@Valid @RequestBody Txn x, Principal p) {
        // Row lock stops two simultaneous issues from overdrawing stock
        if (db.queryForList("SELECT id FROM material WHERE id=? FOR UPDATE", x.materialId()).isEmpty())
            throw bad("Unknown material");
        var stock = db.queryForObject("SELECT " + BALANCE + " FROM stock_txn t WHERE material_id=?", BigDecimal.class, x.materialId());
        if (x.type().equals("OUT") && x.qty().compareTo(stock) > 0) throw bad("Only " + stock + " in stock");
        db.update("INSERT INTO stock_txn(material_id,type,qty,ref,created_by) VALUES(?,?,?,?,?)", x.materialId(), x.type(), x.qty(), x.ref(), p.getName());
    }

    @GetMapping("/report")
    List<Map<String, Object>> report(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        if (to.isBefore(from)) throw bad("End date is before start date");
        var end = to.plusDays(1);
        return db.queryForList("""
                        SELECT code,name,unit,opening,inward,outward,opening+inward-outward closing,
                          ROUND((opening+inward-outward)*unit_cost,2) value FROM (
                        SELECT m.code,m.name,m.unit,m.unit_cost,
                          COALESCE(SUM(IF(t.created_at<?,IF(t.type='IN',t.qty,-t.qty),0)),0) opening,
                          COALESCE(SUM(IF(t.created_at>=? AND t.created_at<? AND t.type='IN',t.qty,0)),0) inward,
                          COALESCE(SUM(IF(t.created_at>=? AND t.created_at<? AND t.type='OUT',t.qty,0)),0) outward
                        FROM material m LEFT JOIN stock_txn t ON t.material_id=m.id GROUP BY m.id) r ORDER BY name""",
                from, from, end, from, end);
    }

    private static ResponseStatusException bad(String m) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
    }

    @ExceptionHandler(ResponseStatusException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(ResponseStatusException e) {
        return Map.of("message", e.getReason());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict() {
        return Map.of("message", "Duplicate code, or the record has stock history");
    }
}
