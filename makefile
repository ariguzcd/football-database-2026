JAR=mssql-jdbc-11.2.0.jre11.jar

build: FootballDB.class PopulateDB.class

FootballDB.class: FootballDB.java
	javac -cp .:$(JAR) FootballDB.java

PopulateDB.class: PopulateDB.java
	javac -cp .:$(JAR) PopulateDB.java

run: FootballDB.class
	java -cp .:$(JAR) FootballDB

populate: PopulateDB.class
	java -cp .:$(JAR) PopulateDB

delete-repopulate: PopulateDB.class
	java -cp .:$(JAR) PopulateDB --delete

clean:
	rm -f FootballDB.class PopulateDB.class
