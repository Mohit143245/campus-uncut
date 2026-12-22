import pandas as pd

file_path = "data/College-Affiliated College.xlsx"

df = pd.read_excel(file_path, header=2)

df = df.rename(columns={
    "Aishe Code": "aishe_code",
    "Name": "name",
    "State": "state",
    "District": "district",
    "Website": "website",
    "Year Of Establishment": "established_year",
    "Location": "location_type",
    "College Type": "college_type",
    "Manegement": "management",
    "University Aishe Code": "university_aishe_code",
    "University Name": "university_name",
    "University Type": "university_type"
})


df.to_csv("data/colleges.csv", index=False)

print("Created colleges.csv")
print("Total colleges:", len(df))

print("CSV created successfully")
print("Rows:", len(df))
print("Columns:", len(df.columns))
print("Unique AISHE codes:", df["aishe_code"].nunique())
print("Missing college names:", df["name"].isna().sum())