INSERT IGNORE INTO material VALUES
(1,'STL-010','MS Plate 10 mm','Steel','IS 2062 E250','kg',68,500,5000,2000),
(2,'CEM-053','OPC 53 Cement','Civil','50 kg bag','bag',390,100,800,300),
(3,'ELC-025','Copper Cable 2.5 sq mm','Electrical','FR PVC','m',32,200,2000,600),
(4,'CON-312','Welding Electrode 3.15 mm','Consumable','E6013','box',540,20,150,60);
INSERT IGNORE INTO stock_txn(id,material_id,type,qty,ref,created_by,created_at) VALUES
(1,1,'IN',1800,'Opening','admin','2026-12-01'),(2,2,'IN',240,'Opening','admin','2026-12-01'),
(3,3,'IN',350,'Opening','admin','2026-12-01'),(4,4,'IN',30,'Opening','admin','2026-12-01'),
(5,3,'OUT',180,'Job EL-14','store','2026-12-10'),(6,4,'OUT',14,'Job FAB-07','store','2026-12-15');
INSERT IGNORE INTO equipment VALUES
(1,'EQ-001','CNC Lathe','Ace Micromatic','Jobber XL','2024-04-15',1850000,'Machine Shop','Available'),
(2,'EQ-002','Diesel Generator 125 kVA','Kirloskar','KG1-125','2023-08-02',920000,'Utility Yard','Under repair');
