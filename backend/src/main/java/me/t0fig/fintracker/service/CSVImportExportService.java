package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.utility.CryptoUtilAesGcm.decrypt;
import static me.t0fig.fintracker.utility.CryptoUtilAesGcm.encrypt;

import de.siegmar.fastcsv.reader.CsvReader;
import de.siegmar.fastcsv.reader.NamedCsvRecord;
import de.siegmar.fastcsv.writer.CsvWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class CSVImportExportService {

  public static final String NAME = "Name";
  public static final String CATEGORY = "Category";
  public static final String AMOUNT = "Amount";
  public static final String TAGS = "Tags";
  public static final String DESCRIPTION = "Description";
  public static final String DATE = "Date";
  TransactionService transactionService;

  public CSVImportExportService(TransactionService transactionService) {
    this.transactionService = transactionService;
  }

  @Transactional(readOnly = true)
  public String export(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      String fieldSeperator,
      Boolean includeHeader,
      Boolean encrypted,
      String password) {
    if (encrypted != null && encrypted) {
      if (password == null) {
        throw new IllegalArgumentException("No password was provided for file encryption!");
      }
    }

    if (fieldSeperator == null) {
      fieldSeperator = ",";
    }
    if (fieldSeperator.length() != 1
        || fieldSeperator.equals("\"")
        || fieldSeperator.equals("\n")
        || fieldSeperator.equals("\r")) {
      throw new IllegalArgumentException(
          "Field separator must be a single character that is not one of the reserved character (\", \n, \r)");
    }
    if (includeHeader == null) {
      includeHeader = true;
    }
    StringWriter sw = new StringWriter();
    CsvWriter csvWriter = CsvWriter.builder().fieldSeparator(fieldSeperator.charAt(0)).build(sw);
    if (includeHeader) {
      csvWriter.writeRecord(NAME, CATEGORY, AMOUNT, TAGS, DESCRIPTION, DATE);
    }
    transactionService
        .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            account, startDate, endDate, category, tags, minAmount, maxAmount)
        .forEach(
            transaction -> {
              csvWriter.writeRecord(
                  transaction.getName(),
                  transaction.getCategory().name(),
                  transaction.getAmount().toString(),
                  transaction.getTags().stream().map(Tag::getName).collect(Collectors.joining("-")),
                  transaction.getDescription(),
                  transaction.getDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
            });
    String content = sw.toString();
    if (encrypted != null && encrypted) {
      return encrypt(password, sw.toString());
    }
    return content;
  }

  @Transactional
  public void importCSV(
      Account account,
      MultipartFile file,
      String fieldSeperator,
      Boolean encrypted,
      String password)
      throws Exception {
    if (file.getContentType() == null || !file.getContentType().equals("text/csv")) {
      throw new IllegalArgumentException("The file type should be csv!!");
    }
    String csv;
    try {
      csv = new String(file.getBytes());
    } catch (IOException e) {
      throw new RuntimeException("There was an error when reading csv file: " + e);
    }
    if (encrypted != null && encrypted) {
      if (password == null) {
        throw new IllegalArgumentException("No password was provided for the encrypted file!");
      }
      csv = decrypt(password, csv);
    }
    if (fieldSeperator == null) {
      fieldSeperator = ",";
    }
    if (fieldSeperator.length() != 1
        || fieldSeperator.equals("\"")
        || fieldSeperator.equals("\n")
        || fieldSeperator.equals("\r")) {
      throw new IllegalArgumentException(
          "Field separator must be a single character that is not one of the reserved character (\", \n, \r)");
    }
    try (CsvReader<NamedCsvRecord> csvReader =
        CsvReader.builder().fieldSeparator(fieldSeperator.charAt(0)).ofNamedCsvRecord(csv)) {
      csvReader.forEach(
          rec -> {
            Transaction transaction =
                Transaction.builder()
                    .name(rec.getField(NAME))
                    .category(Category.valueOf(rec.getField(CATEGORY)))
                    .amount(new BigDecimal(rec.getField(AMOUNT)).setScale(2, RoundingMode.HALF_UP))
                    .tags(
                        Stream.of(rec.getField(TAGS).split("-"))
                            .map(Tag::new)
                            .collect(Collectors.toSet()))
                    .description(rec.getField(DESCRIPTION))
                    .date(
                        LocalDate.parse(
                            rec.getField(DATE), DateTimeFormatter.ofPattern("dd.MM.yyyy")))
                    .build();
            transactionService.add(account, transaction);
          });
    } catch (IOException e) {
      throw new RuntimeException("There was an error when reading csv file: " + e);
    } catch (NoSuchElementException ex) {
      throw new IllegalArgumentException("CSV file does not contain correct headers!");
    } catch (Exception ex) {
      throw new IllegalArgumentException("CSV file contains invalid data!");
    }
  }
}
