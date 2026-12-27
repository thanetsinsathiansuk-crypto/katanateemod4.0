Solar Katana - Minecraft 1.20.1 Forge

วิธีทำเป็น .jar (ไม่ต้องลงโปรแกรม)
1. สร้าง repo ใหม่บน GitHub
2. แตก zip แล้วอัปโหลดไฟล์ทั้งหมดขึ้น repo (ต้องมีโฟลเดอร์ .github ด้วย
   ถ้าอัปโหลดผ่านเว็บแล้ว .github ไม่ขึ้น ให้กด Add file > Create new file
   ตั้งชื่อ .github/workflows/build.yml แล้ววางเนื้อหาจากไฟล์นั้น)
3. ไปที่แท็บ Actions รอให้ build เสร็จ (ติ๊กเขียว)
4. โหลด solarkatana-jar จากหน้า run นั้น แตกแล้วเอา .jar ใส่โฟลเดอร์ mods

รับดาบ: /give @s solarkatana:solar_katana  (หรือแท็บ Combat ใน Creative)
คลิกซ้าย = คลื่นฟันแหลม (ทำลายบล็อก) | C = ฟันผิวโลก (ลบบล็อกข้างหน้า กว้าง 300 หนา 8 ยาว 300 ตามทิศเมาส์) | V = Cut Screen

คำเตือน: ทั้ง 3 สกิลทำลายบล็อกถาวร ย้อนกลับไม่ได้ ควรลองในโลกใหม่
ตั้ง Render Distance 16 เพื่อ(ทั้ง render และ simulation) ให้สกิล C ลบได้ไกลครบ
